package com.example.aismartcockpit.vehicle.service;

import com.example.aismartcockpit.command.entity.VehicleCommandEntity;
import com.example.aismartcockpit.command.model.CommandExecutionResult;
import com.example.aismartcockpit.command.model.CommandStatus;
import com.example.aismartcockpit.command.model.CommandType;
import com.example.aismartcockpit.command.model.CreateVehicleCommandRequest;
import com.example.aismartcockpit.command.repository.VehicleCommandRepository;
import com.example.aismartcockpit.common.error.BusinessException;
import com.example.aismartcockpit.device.adapter.VehicleDeviceAdapter;
import com.example.aismartcockpit.device.model.DeviceCommand;
import com.example.aismartcockpit.device.model.DeviceResult;
import com.example.aismartcockpit.device.model.VehicleState;
import com.example.aismartcockpit.vehicle.model.VehicleStatusResponse;
import com.example.aismartcockpit.vehicle.repository.VehicleRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

@Service
public class VehicleControlService {

	private static final int MIN_TEMPERATURE = 16;
	private static final int MAX_TEMPERATURE = 30;

	private final VehicleRepository vehicleRepository;
	private final VehicleCommandRepository commandRepository;
	private final VehicleDeviceAdapter deviceAdapter;
	private final ObjectMapper objectMapper;

	public VehicleControlService(
			VehicleRepository vehicleRepository,
			VehicleCommandRepository commandRepository,
			VehicleDeviceAdapter deviceAdapter,
			ObjectMapper objectMapper
	) {
		this.vehicleRepository = vehicleRepository;
		this.commandRepository = commandRepository;
		this.deviceAdapter = deviceAdapter;
		this.objectMapper = objectMapper;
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

	@Transactional
	public CommandExecutionResult executeCommand(
			String vehicleId,
			CreateVehicleCommandRequest request,
			String requestedBy,
			String idempotencyKey
	) {
		requireVehicle(vehicleId);
		validateCommand(request);

		if (idempotencyKey != null && !idempotencyKey.isBlank()) {
			var existing = commandRepository.findByVehicleIdAndIdempotencyKey(
					vehicleId,
					idempotencyKey
			);
			if (existing.isPresent()) {
				return toResult(existing.get());
			}
		}

		String commandId = "CMD-" + UUID.randomUUID();
		VehicleCommandEntity command = new VehicleCommandEntity(
				commandId,
				vehicleId,
				requestedBy,
				request.commandType(),
				writeJson(request.parameters()),
				normalizeIdempotencyKey(idempotencyKey)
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

		return toResult(command);
	}

	@Transactional(readOnly = true)
	public CommandExecutionResult getCommand(String commandId) {
		return commandRepository.findById(commandId)
				.map(this::toResult)
				.orElseThrow(() -> new BusinessException(
						"COMMAND_NOT_FOUND",
						"command does not exist: " + commandId,
						HttpStatus.NOT_FOUND
				));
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
