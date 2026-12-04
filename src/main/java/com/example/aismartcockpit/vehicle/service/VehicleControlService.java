package com.example.aismartcockpit.vehicle.service;

import com.example.aismartcockpit.command.entity.VehicleCommandEntity;
import com.example.aismartcockpit.command.model.CommandExecutionResult;
import com.example.aismartcockpit.command.model.CommandStatus;
import com.example.aismartcockpit.command.model.CommandType;
import com.example.aismartcockpit.command.model.CreateVehicleCommandRequest;
import com.example.aismartcockpit.command.repository.VehicleCommandRepository;
import com.example.aismartcockpit.command.service.KeyedLockManager;
import com.example.aismartcockpit.common.error.BusinessException;
import com.example.aismartcockpit.device.adapter.VehicleDeviceAdapter;
import com.example.aismartcockpit.device.model.DeviceCommand;
import com.example.aismartcockpit.device.model.DeviceResult;
import com.example.aismartcockpit.device.model.VehicleState;
import com.example.aismartcockpit.device.model.WindowState;
import com.example.aismartcockpit.vehicle.model.VehicleStatusResponse;
import com.example.aismartcockpit.vehicle.repository.VehicleRepository;
import com.example.aismartcockpit.websocket.VehicleCommandCompletedEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class VehicleControlService {

	private static final int MIN_TEMPERATURE = 16;
	private static final int MAX_TEMPERATURE = 30;
	private static final int MAX_FAN_LEVEL = 5;
	private static final Pattern HEX_COLOR = Pattern.compile("^#[0-9A-Fa-f]{6}$");
	private static final Set<String> CLIMATE_MODES = Set.of(
			"AUTO",
			"COOL",
			"HEAT",
			"DRY",
			"FAN"
	);
	private static final Set<String> AIR_CARE_MODES = Set.of(
			"AUTO",
			"HUMIDIFY",
			"CLEAN"
	);

	private final VehicleRepository vehicleRepository;
	private final VehicleCommandRepository commandRepository;
	private final VehicleDeviceAdapter deviceAdapter;
	private final ObjectMapper objectMapper;
	private final KeyedLockManager lockManager;
	private final TransactionTemplate transactionTemplate;
	private final ApplicationEventPublisher eventPublisher;

	public VehicleControlService(
			VehicleRepository vehicleRepository,
			VehicleCommandRepository commandRepository,
			VehicleDeviceAdapter deviceAdapter,
			ObjectMapper objectMapper,
			KeyedLockManager lockManager,
			PlatformTransactionManager transactionManager,
			ApplicationEventPublisher eventPublisher
	) {
		this.vehicleRepository = vehicleRepository;
		this.commandRepository = commandRepository;
		this.deviceAdapter = deviceAdapter;
		this.objectMapper = objectMapper;
		this.lockManager = lockManager;
		this.eventPublisher = eventPublisher;
		this.transactionTemplate = new TransactionTemplate(transactionManager);
		this.transactionTemplate.setPropagationBehavior(
				TransactionDefinition.PROPAGATION_REQUIRES_NEW
		);
	}

	@Transactional(readOnly = true)
	public VehicleStatusResponse getStatus(String vehicleId) {
		requireVehicle(vehicleId);
		DeviceResult result = deviceAdapter.getDeviceStatus(vehicleId);
		if (!result.success()) {
			throw new BusinessException(
					result.code(),
					result.message(),
					HttpStatus.NOT_FOUND
			);
		}
		return new VehicleStatusResponse(result.stateVersion(), result.state());
	}

	public CommandExecutionResult executeCommand(
			String vehicleId,
			CreateVehicleCommandRequest request,
			String requestedBy,
			String idempotencyKey
	) {
		requireVehicle(vehicleId);
		validateCommand(request);
		String payloadHash = idempotencyPayloadHash(request);
		String normalizedKey = normalizeIdempotencyKey(idempotencyKey);

		if (normalizedKey == null) {
			return executeInNewTransaction(
					vehicleId,
					request,
					requestedBy,
					null,
					payloadHash
			);
		}

		String lockKey = vehicleId + "\n" + normalizedKey;
		return lockManager.withLock(lockKey, () -> {
			try {
				return executeInNewTransaction(
						vehicleId,
						request,
						requestedBy,
						normalizedKey,
						payloadHash
				);
			}
			catch (DataIntegrityViolationException exception) {
				return resolveConcurrentDuplicate(
						vehicleId,
						normalizedKey,
						payloadHash
				);
			}
		});
	}

	private CommandExecutionResult executeInNewTransaction(
			String vehicleId,
			CreateVehicleCommandRequest request,
			String requestedBy,
			String idempotencyKey,
			String payloadHash
	) {
		CommandExecutionResult result = transactionTemplate.execute(status ->
				executeCommandInTransaction(
						vehicleId,
						request,
						requestedBy,
						idempotencyKey,
						payloadHash
				)
		);
		if (result == null) {
			throw new IllegalStateException("vehicle command transaction returned null");
		}
		return result;
	}

	private CommandExecutionResult executeCommandInTransaction(
			String vehicleId,
			CreateVehicleCommandRequest request,
			String requestedBy,
			String idempotencyKey,
			String payloadHash
	) {
		if (idempotencyKey != null) {
			var existing = commandRepository.findByVehicleIdAndIdempotencyKey(
					vehicleId,
					idempotencyKey
			);
			if (existing.isPresent()) {
				return matchExisting(existing.get(), payloadHash);
			}
		}

		String commandId = "CMD-" + UUID.randomUUID();
		VehicleCommandEntity command = new VehicleCommandEntity(
				commandId,
				vehicleId,
				requestedBy,
				request.commandType(),
				writeJson(request.parameters()),
				idempotencyKey,
				payloadHash
		);
		commandRepository.saveAndFlush(command);

		command.markExecuting();
		commandRepository.saveAndFlush(command);

		DeviceResult deviceResult = deviceAdapter.executeCommand(
				vehicleId,
				new DeviceCommand(request.commandType().name(), request.parameters())
		);

		if (deviceResult.success()) {
			command.markSucceeded(writeJson(deviceResult));
		}
		else {
			command.markFailed(deviceResult.code(), deviceResult.message());
		}
		commandRepository.saveAndFlush(command);

		CommandExecutionResult result = toResult(command);
		eventPublisher.publishEvent(new VehicleCommandCompletedEvent(result));
		return result;
	}

	private CommandExecutionResult resolveConcurrentDuplicate(
			String vehicleId,
			String idempotencyKey,
			String payloadHash
	) {
		for (int attempt = 0; attempt < 5; attempt++) {
			CommandExecutionResult result = transactionTemplate.execute(status ->
					commandRepository.findByVehicleIdAndIdempotencyKey(
							vehicleId,
							idempotencyKey
					)
					.map(command -> matchExisting(command, payloadHash))
					.orElse(null)
			);
			if (result != null) {
				return result;
			}
			try {
				Thread.sleep(25);
			}
			catch (InterruptedException exception) {
				Thread.currentThread().interrupt();
				break;
			}
		}
		throw new BusinessException(
				"IDEMPOTENCY_REQUEST_IN_PROGRESS",
				"an idempotent request with this key is still in progress",
				HttpStatus.CONFLICT
		);
	}

	private CommandExecutionResult matchExisting(
			VehicleCommandEntity command,
			String payloadHash
	) {
		if (payloadHash.equals(command.getIdempotencyPayloadHash())) {
			return toResult(command);
		}
		throw new BusinessException(
				"IDEMPOTENCY_KEY_REUSED",
				"idempotency key was already used with different parameters",
				HttpStatus.CONFLICT
		);
	}

	@Transactional(readOnly = true)
	public CommandExecutionResult getCommand(String commandId) {
		return findCommand(commandId)
				.orElseThrow(() -> new BusinessException(
						"COMMAND_NOT_FOUND",
						"command does not exist: " + commandId,
						HttpStatus.NOT_FOUND
				));
	}

	@Transactional(readOnly = true)
	public Optional<CommandExecutionResult> findCommand(String commandId) {
		return commandRepository.findById(commandId)
				.map(this::toResult);
	}

	private void requireVehicle(String vehicleId) {
		if (!vehicleRepository.existsById(vehicleId)) {
			throw new BusinessException(
					"VEHICLE_NOT_FOUND",
					"vehicle does not exist: " + vehicleId,
					HttpStatus.NOT_FOUND
			);
		}
	}

	public void validateCommand(CreateVehicleCommandRequest request) {
		switch (request.commandType()) {
			case SET_CLIMATE_POWER -> validateClimatePower(request.parameters());
			case SET_CLIMATE_TEMPERATURE -> validateClimateTemperature(
					request.parameters()
			);
			case SET_SEAT_VENTILATION -> validateSeatVentilation(
					request.parameters()
			);
			case SET_WINDOW_POSITION -> validateWindowPosition(
					request.parameters()
			);
			case SET_AMBIENT_LIGHT -> validateAmbientLight(request.parameters());
			case SET_DOOR_LOCK -> validateDoorLock(request.parameters());
			case SET_CLIMATE_MODE -> validateClimateMode(request.parameters());
			case SET_CLIMATE_FAN_LEVEL -> validateFanLevel(
					request.parameters()
			);
			case SET_AIR_CARE_MODE -> validateAirCare(
					request.parameters()
			);
			case SET_VOLUME -> validateVolume(request.parameters());
			case SET_MEDIA_PLAYBACK -> validateMediaPlayback(
					request.parameters()
			);
			default -> throw unsupportedCommand(request.commandType());
		}
	}

	private void validateClimatePower(JsonNode parameters) {
		JsonNode power = parameters.get("power");
		if (power == null || !power.isBoolean()) {
			throw new BusinessException(
					"INVALID_CLIMATE_POWER",
					"parameters.power must be a boolean",
					HttpStatus.BAD_REQUEST
			);
		}
	}

	private void validateClimateTemperature(JsonNode parameters) {
		JsonNode temperature = parameters.get("temperature");
		if (temperature == null || !temperature.isIntegralNumber()) {
			throw new BusinessException(
					"INVALID_TEMPERATURE",
					"parameters.temperature must be an integer",
					HttpStatus.BAD_REQUEST
			);
		}

		int value = temperature.asInt();
		if (value < MIN_TEMPERATURE || value > MAX_TEMPERATURE) {
			throw new BusinessException(
					"INVALID_TEMPERATURE",
					"temperature must be between "
							+ MIN_TEMPERATURE + " and " + MAX_TEMPERATURE,
					HttpStatus.BAD_REQUEST
			);
		}
	}

	private void validateSeatVentilation(JsonNode parameters) {
		JsonNode level = parameters.get("level");
		if (level == null || !level.isIntegralNumber()) {
			throw new BusinessException(
					"INVALID_SEAT_VENTILATION",
					"parameters.level must be an integer",
					HttpStatus.BAD_REQUEST
			);
		}
		int value = level.asInt();
		if (value < 0 || value > 3) {
			throw new BusinessException(
					"INVALID_SEAT_VENTILATION",
					"seat ventilation level must be between 0 and 3",
					HttpStatus.BAD_REQUEST
			);
		}
	}

	private void validateWindowPosition(JsonNode parameters) {
		JsonNode position = parameters.get("position");
		JsonNode percent = parameters.get("percent");
		if (position == null || !position.isString()) {
			throw new BusinessException(
					"INVALID_WINDOW_POSITION",
					"parameters.position must be a string",
					HttpStatus.BAD_REQUEST
			);
		}
		String positionValue = position.asString();
		if (!"ALL".equals(positionValue)
				&& !WindowState.POSITIONS.contains(positionValue)) {
			throw new BusinessException(
					"INVALID_WINDOW_POSITION",
					"unsupported window position: " + positionValue,
					HttpStatus.BAD_REQUEST
			);
		}
		if (percent == null
				|| !percent.isIntegralNumber()
				|| percent.asInt() < 0
				|| percent.asInt() > 100) {
			throw new BusinessException(
					"INVALID_WINDOW_PERCENT",
					"window percent must be between 0 and 100",
					HttpStatus.BAD_REQUEST
			);
		}
	}

	private void validateAmbientLight(JsonNode parameters) {
		JsonNode power = parameters.get("power");
		JsonNode color = parameters.get("color");
		JsonNode brightness = parameters.get("brightness");
		if (power == null && color == null && brightness == null) {
			throw new BusinessException(
					"INVALID_AMBIENT_LIGHT",
					"at least one ambient light parameter is required",
					HttpStatus.BAD_REQUEST
			);
		}
		if (power != null && !power.isBoolean()) {
			throw new BusinessException(
					"INVALID_AMBIENT_LIGHT",
					"ambient light power must be a boolean",
					HttpStatus.BAD_REQUEST
			);
		}
		if (color != null
				&& (!color.isString() || !HEX_COLOR.matcher(color.asString()).matches())) {
			throw new BusinessException(
					"INVALID_AMBIENT_LIGHT",
					"ambient light color must use #RRGGBB",
					HttpStatus.BAD_REQUEST
			);
		}
		if (brightness != null
				&& (!brightness.isIntegralNumber()
						|| brightness.asInt() < 0
						|| brightness.asInt() > 100)) {
			throw new BusinessException(
					"INVALID_AMBIENT_LIGHT",
					"ambient light brightness must be between 0 and 100",
					HttpStatus.BAD_REQUEST
			);
		}
	}

	private void validateDoorLock(JsonNode parameters) {
		JsonNode locked = parameters.get("locked");
		if (locked == null || !locked.isBoolean()) {
			throw new BusinessException(
					"INVALID_DOOR_LOCK",
					"parameters.locked must be a boolean",
					HttpStatus.BAD_REQUEST
			);
		}
	}

	private void validateClimateMode(JsonNode parameters) {
		JsonNode mode = parameters.get("mode");
		if (mode == null
				|| !mode.isString()
				|| !CLIMATE_MODES.contains(mode.asString())) {
			throw new BusinessException(
					"INVALID_CLIMATE_MODE",
					"climate mode must be AUTO, COOL, HEAT, DRY or FAN",
					HttpStatus.BAD_REQUEST
			);
		}
	}

	private void validateFanLevel(JsonNode parameters) {
		JsonNode level = parameters.get("level");
		if (level == null
				|| !level.isIntegralNumber()
				|| level.asInt() < 0
				|| level.asInt() > MAX_FAN_LEVEL) {
			throw new BusinessException(
					"INVALID_FAN_LEVEL",
					"fan level must be between 0 and " + MAX_FAN_LEVEL,
					HttpStatus.BAD_REQUEST
			);
		}
	}

	private void validateAirCare(JsonNode parameters) {
		JsonNode mode = parameters.get("mode");
		JsonNode humidity = parameters.get("humidity");
		JsonNode ionizer = parameters.get("ionizer");
		if (mode == null
				|| !mode.isString()
				|| !AIR_CARE_MODES.contains(mode.asString())) {
			throw new BusinessException(
					"INVALID_AIR_CARE_MODE",
					"air care mode must be AUTO, HUMIDIFY or CLEAN",
					HttpStatus.BAD_REQUEST
			);
		}
		if (humidity != null
				&& (!humidity.isIntegralNumber()
						|| humidity.asInt() < 20
						|| humidity.asInt() > 80)) {
			throw new BusinessException(
					"INVALID_AIR_CARE_HUMIDITY",
					"air care humidity must be between 20 and 80",
					HttpStatus.BAD_REQUEST
			);
		}
		if (ionizer != null && !ionizer.isBoolean()) {
			throw new BusinessException(
					"INVALID_AIR_CARE_IONIZER",
					"air care ionizer must be a boolean",
					HttpStatus.BAD_REQUEST
			);
		}
	}

	private void validateVolume(JsonNode parameters) {
		JsonNode volume = parameters.get("volume");
		JsonNode muted = parameters.get("muted");
		if (volume == null && muted == null) {
			throw new BusinessException(
					"INVALID_VOLUME",
					"at least one of volume or muted is required",
					HttpStatus.BAD_REQUEST
			);
		}
		if (volume != null
				&& (!volume.isIntegralNumber()
						|| volume.asInt() < 0
						|| volume.asInt() > 100)) {
			throw new BusinessException(
					"INVALID_VOLUME",
					"volume must be between 0 and 100",
					HttpStatus.BAD_REQUEST
			);
		}
		if (muted != null && !muted.isBoolean()) {
			throw new BusinessException(
					"INVALID_VOLUME",
					"muted must be a boolean",
					HttpStatus.BAD_REQUEST
			);
		}
	}

	private void validateMediaPlayback(JsonNode parameters) {
		JsonNode playing = parameters.get("playing");
		if (playing == null || !playing.isBoolean()) {
			throw new BusinessException(
					"INVALID_MEDIA_PLAYBACK",
					"parameters.playing must be a boolean",
					HttpStatus.BAD_REQUEST
			);
		}
		JsonNode track = parameters.get("track");
		JsonNode artist = parameters.get("artist");
		if (track != null
				&& (!track.isString() || track.asString().length() > 128)) {
			throw new BusinessException(
					"INVALID_MEDIA_PLAYBACK",
					"track must be a string with at most 128 characters",
					HttpStatus.BAD_REQUEST
			);
		}
		if (artist != null
				&& (!artist.isString() || artist.asString().length() > 128)) {
			throw new BusinessException(
					"INVALID_MEDIA_PLAYBACK",
					"artist must be a string with at most 128 characters",
					HttpStatus.BAD_REQUEST
			);
		}
	}

	private BusinessException unsupportedCommand(CommandType commandType) {
		return new BusinessException(
				"UNSUPPORTED_COMMAND",
				"unsupported command: " + commandType,
				HttpStatus.BAD_REQUEST
		);
	}

	private CommandExecutionResult toResult(VehicleCommandEntity command) {
		DeviceResult result = command.getResultJson() == null
				? null
				: readJson(command.getResultJson(), DeviceResult.class);
		VehicleState state = result == null ? null : result.state();
		long stateVersion = result == null ? 0 : result.stateVersion();
		String message = result == null
				? command.getErrorMessage()
				: result.message();

		return new CommandExecutionResult(
				command.getCommandId(),
				command.getVehicleId(),
				command.getCommandType(),
				command.getStatus(),
				state,
				stateVersion,
				message,
				command.getCreatedAt(),
				command.getCompletedAt()
		);
	}

	private String normalizeIdempotencyKey(String idempotencyKey) {
		return idempotencyKey == null || idempotencyKey.isBlank()
				? null
				: idempotencyKey;
	}

	private String idempotencyPayloadHash(CreateVehicleCommandRequest request) {
		String canonical = request.commandType().name()
				+ "\n"
				+ canonicalJson(request.parameters());
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256")
					.digest(canonical.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		}
		catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is not available", exception);
		}
	}

	private String canonicalJson(JsonNode node) {
		if (node == null || node.isNull()) {
			return "null";
		}
		if (node.isObject()) {
			List<String> fields = new ArrayList<>();
			node.propertyNames().forEach(fields::add);
			fields.sort(String::compareTo);
			StringBuilder result = new StringBuilder("{");
			for (int index = 0; index < fields.size(); index++) {
				if (index > 0) {
					result.append(',');
				}
				String field = fields.get(index);
				result.append(writeJson(field))
						.append(':')
						.append(canonicalJson(node.get(field)));
			}
			return result.append('}').toString();
		}
		if (node.isArray()) {
			StringBuilder result = new StringBuilder("[");
			for (int index = 0; index < node.size(); index++) {
				if (index > 0) {
					result.append(',');
				}
				result.append(canonicalJson(node.get(index)));
			}
			return result.append(']').toString();
		}
		return node.toString();
	}

	private String writeJson(Object value) {
		try {
			return objectMapper.writeValueAsString(value);
		}
		catch (JacksonException exception) {
			throw new IllegalStateException("could not serialize command data", exception);
		}
	}

	private <T> T readJson(String json, Class<T> type) {
		try {
			return objectMapper.readValue(json, type);
		}
		catch (JacksonException exception) {
			throw new IllegalStateException("could not deserialize command data", exception);
		}
	}
}
