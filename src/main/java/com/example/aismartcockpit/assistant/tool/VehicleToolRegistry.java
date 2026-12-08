package com.example.aismartcockpit.assistant.tool;

import com.example.aismartcockpit.assistant.model.AgentAction;
import com.example.aismartcockpit.command.model.CommandExecutionResult;
import com.example.aismartcockpit.command.model.CommandStatus;
import com.example.aismartcockpit.command.model.CommandType;
import com.example.aismartcockpit.command.model.CreateVehicleCommandRequest;
import com.example.aismartcockpit.eval.model.EvalToolCall;
import com.example.aismartcockpit.eval.trace.EvalTraceContext;
import com.example.aismartcockpit.vehicle.service.VehicleControlService;
import com.example.aismartcockpit.vehicle.spec.VehicleCommandCatalog;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.UUID;

@Component
public class VehicleToolRegistry {

	private final VehicleControlService vehicleControlService;
	private final VehicleCommandCatalog commandCatalog;

	public VehicleToolRegistry(
			VehicleControlService vehicleControlService,
			VehicleCommandCatalog commandCatalog
	) {
		this.vehicleControlService = vehicleControlService;
		this.commandCatalog = commandCatalog;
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
						commandCatalog.commandTypeForTool(action.tool()),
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
		CommandType commandType = commandCatalog.commandTypeForTool(action.tool());
		return new CreateVehicleCommandRequest(commandType, action.parameters());
	}
}
