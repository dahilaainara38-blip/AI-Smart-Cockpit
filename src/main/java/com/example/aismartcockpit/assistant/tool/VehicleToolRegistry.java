package com.example.aismartcockpit.assistant.tool;

import com.example.aismartcockpit.assistant.model.AgentAction;
import com.example.aismartcockpit.command.model.CommandExecutionResult;
import com.example.aismartcockpit.command.model.CommandStatus;
import com.example.aismartcockpit.command.model.CommandType;
import com.example.aismartcockpit.command.model.CreateVehicleCommandRequest;
import com.example.aismartcockpit.common.error.BusinessException;
import com.example.aismartcockpit.eval.model.EvalToolCall;
import com.example.aismartcockpit.eval.trace.EvalTraceContext;
import com.example.aismartcockpit.vehicle.service.VehicleControlService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.time.LocalDateTime;
import java.util.UUID;

@Component
public class VehicleToolRegistry {

	private static final Map<String, CommandType> TOOL_TYPES = Map.ofEntries(
			Map.entry("set_climate_power", CommandType.SET_CLIMATE_POWER),
			Map.entry(
					"set_climate_temperature",
					CommandType.SET_CLIMATE_TEMPERATURE
			),
			Map.entry("set_seat_ventilation", CommandType.SET_SEAT_VENTILATION),
			Map.entry("set_window_position", CommandType.SET_WINDOW_POSITION),
			Map.entry("set_ambient_light", CommandType.SET_AMBIENT_LIGHT),
			Map.entry("set_door_lock", CommandType.SET_DOOR_LOCK),
			Map.entry("set_climate_mode", CommandType.SET_CLIMATE_MODE),
			Map.entry(
					"set_climate_fan_level",
					CommandType.SET_CLIMATE_FAN_LEVEL
			),
			Map.entry("set_air_care_mode", CommandType.SET_AIR_CARE_MODE),
			Map.entry("set_volume", CommandType.SET_VOLUME),
			Map.entry("set_media_playback", CommandType.SET_MEDIA_PLAYBACK)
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
		long started = System.nanoTime();
		EvalTraceContext.TraceState trace = EvalTraceContext.current();
		String injectedFault = EvalTraceContext.consumeToolFault(action.tool());
		if (injectedFault != null) {
			LocalDateTime now = LocalDateTime.now();
			String message = injectedFault.equals("TOOL_TIMEOUT")
					? "tool timed out during evaluation"
					: "tool failed during evaluation";
			CommandExecutionResult failed = new CommandExecutionResult(
					"EVAL-FAIL-" + UUID.randomUUID(),
					vehicleId,
					TOOL_TYPES.get(action.tool()),
					CommandStatus.FAILED,
					null,
					0,
					message,
					now,
					now
			);
			recordToolCall(
					trace,
					action,
					failed,
					injectedFault,
					message,
					started
			);
			return failed;
		}
		try {
			CommandExecutionResult result = vehicleControlService.executeCommand(
					vehicleId,
					toRequest(action),
					requestedBy,
					idempotencyKey
			);
			recordToolCall(trace, action, result, null, null, started);
			return result;
		}
		catch (RuntimeException exception) {
			recordToolCall(
					trace,
					action,
					null,
					"TOOL_EXCEPTION",
					exception.getMessage(),
					started
			);
			throw exception;
		}
	}

	private void recordToolCall(
			EvalTraceContext.TraceState trace,
			AgentAction action,
			CommandExecutionResult result,
			String errorCode,
			String errorMessage,
			long started
	) {
		if (trace == null) {
			return;
		}
		EvalTraceContext.recordToolCall(new EvalToolCall(
				trace.toolCalls().size() + 1,
				action.tool(),
				action.parameters(),
				result == null ? "FAILED" : result.status().name(),
				result,
				result == null ? null : result.commandId(),
				errorCode,
				errorMessage,
				(System.nanoTime() - started) / 1_000_000
		));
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
