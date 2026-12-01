package com.example.aismartcockpit.assistant.tool;

import com.example.aismartcockpit.assistant.model.AgentAction;
import com.example.aismartcockpit.command.model.CommandExecutionResult;
import com.example.aismartcockpit.command.model.CommandType;
import com.example.aismartcockpit.command.model.CreateVehicleCommandRequest;
import com.example.aismartcockpit.common.error.BusinessException;
import com.example.aismartcockpit.vehicle.service.VehicleControlService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class VehicleToolRegistry {

	private static final Map<String, CommandType> TOOL_TYPES = Map.of(
			"set_climate_power", CommandType.SET_CLIMATE_POWER,
			"set_climate_temperature", CommandType.SET_CLIMATE_TEMPERATURE,
			"set_seat_ventilation", CommandType.SET_SEAT_VENTILATION,
			"set_window_position", CommandType.SET_WINDOW_POSITION,
			"set_ambient_light", CommandType.SET_AMBIENT_LIGHT,
			"set_door_lock", CommandType.SET_DOOR_LOCK
	);

	private final VehicleControlService vehicleControlService;

	public VehicleToolRegistry(VehicleControlService vehicleControlService) {
		this.vehicleControlService = vehicleControlService;
	}

	public void validate(AgentAction action) {
		vehicleControlService.validateCommand(toRequest(action));
	}

	public CommandExecutionResult execute(
			String vehicleId,
			AgentAction action,
			String requestedBy,
			String idempotencyKey
	) {
		return vehicleControlService.executeCommand(
				vehicleId,
				toRequest(action),
				requestedBy,
				idempotencyKey
		);
	}

	private CreateVehicleCommandRequest toRequest(AgentAction action) {
		CommandType commandType = TOOL_TYPES.get(action.tool());
		if (commandType == null) {
			throw new BusinessException(
					"UNSUPPORTED_TOOL",
					"unsupported vehicle tool: " + action.tool(),
					HttpStatus.BAD_REQUEST
			);
		}
		return new CreateVehicleCommandRequest(commandType, action.parameters());
	}
}
