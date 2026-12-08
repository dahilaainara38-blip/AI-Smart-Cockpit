package com.example.aismartcockpit.vehicle.service;

import com.example.aismartcockpit.command.entity.VehicleCommandEntity;
import com.example.aismartcockpit.command.model.CommandExecutionResult;
import com.example.aismartcockpit.command.model.CommandStatus;
import com.example.aismartcockpit.command.model.CreateVehicleCommandRequest;
import com.example.aismartcockpit.command.repository.VehicleCommandRepository;
import com.example.aismartcockpit.command.service.KeyedLockManager;
import com.example.aismartcockpit.common.error.BusinessException;
import com.example.aismartcockpit.device.adapter.VehicleDeviceAdapter;
import com.example.aismartcockpit.device.model.DeviceCommand;
import com.example.aismartcockpit.device.model.DeviceResult;
import com.example.aismartcockpit.device.model.VehicleState;
import com.example.aismartcockpit.vehicle.model.VehicleStatusResponse;
import com.example.aismartcockpit.vehicle.repository.VehicleRepository;
import com.example.aismartcockpit.vehicle.spec.VehicleCommandCatalog;
import com.example.aismartcockpit.vehicle.spec.VehicleCommandSpec;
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

@Service
public class VehicleControlService {

	private final VehicleRepository vehicleRepository;
	private final VehicleCommandRepository commandRepository;
	private final VehicleDeviceAdapter deviceAdapter;
	private final VehicleCommandCatalog commandCatalog;
	private final ObjectMapper objectMapper;
	private final KeyedLockManager lockManager;
	private final TransactionTemplate transactionTemplate;
	private final ApplicationEventPublisher eventPublisher;

	public VehicleControlService(
			VehicleRepository vehicleRepository,
			VehicleCommandRepository commandRepository,
			VehicleDeviceAdapter deviceAdapter,
			VehicleCommandCatalog commandCatalog,
			ObjectMapper objectMapper,
			KeyedLockManager lockManager,
			PlatformTransactionManager transactionManager,
			ApplicationEventPublisher eventPublisher
	) {
		this.vehicleRepository = vehicleRepository;
		this.commandRepository = commandRepository;
		this.deviceAdapter = deviceAdapter;
		this.commandCatalog = commandCatalog;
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
		VehicleCommandSpec<?> spec = commandCatalog.requireByType(
				request.commandType()
		);
		validateWithCatalog(spec, request.parameters());
	}

	private <P> void validateWithCatalog(
			VehicleCommandSpec<P> spec,
			JsonNode parameters
	) {
		commandCatalog.parseAndValidate(spec, parameters);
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
