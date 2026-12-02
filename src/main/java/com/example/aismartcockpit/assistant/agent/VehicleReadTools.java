package com.example.aismartcockpit.assistant.agent;

import com.example.aismartcockpit.device.model.VehicleState;
import com.example.aismartcockpit.eval.model.EvalToolCall;
import com.example.aismartcockpit.eval.trace.EvalTraceContext;
import com.example.aismartcockpit.vehicle.service.VehicleControlService;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.function.Supplier;

@Component
public class VehicleReadTools {

	private static final String VEHICLE_ID_KEY = "vehicleId";
	private static final String TRACE_KEY = "toolInvocationTrace";

	private final VehicleControlService vehicleControlService;
	private final ObjectMapper objectMapper;

	public VehicleReadTools(
			VehicleControlService vehicleControlService,
			ObjectMapper objectMapper
	) {
		this.vehicleControlService = vehicleControlService;
		this.objectMapper = objectMapper;
	}

	@Tool(description = "Get the current complete vehicle status and state version")
	public String getVehicleStatus(ToolContext context) {
		return execute(context, "get_vehicle_status", () -> {
			VehicleState state = state(context);
			return objectMapper.writeValueAsString(state);
		});
	}

	@Tool(description = "Get the current climate power, temperature, fan level and mode")
	public String getClimateStatus(ToolContext context) {
		return execute(
				context,
				"get_climate_status",
				() -> objectMapper.writeValueAsString(state(context).climate())
		);
	}

	@Tool(description = "Get the current seat ventilation and heating levels")
	public String getSeatStatus(ToolContext context) {
		return execute(
				context,
				"get_seat_status",
				() -> objectMapper.writeValueAsString(state(context).seat())
		);
	}

	@Tool(description = "Get the current opening percentage of each window")
	public String getWindowStatus(ToolContext context) {
		return execute(
				context,
				"get_window_status",
				() -> objectMapper.writeValueAsString(state(context).windows())
		);
	}

	@Tool(description = "Get the current ambient light power, color and brightness")
	public String getAmbientLightStatus(ToolContext context) {
		return execute(
				context,
				"get_ambient_light_status",
				() -> objectMapper.writeValueAsString(
						state(context).ambientLight()
				)
		);
	}

	private VehicleState state(ToolContext context) {
		String vehicleId = (String) context.getContext().get(VEHICLE_ID_KEY);
		if (vehicleId == null || vehicleId.isBlank()) {
			throw new IllegalStateException("vehicleId is missing from tool context");
		}
		return vehicleControlService.getStatus(vehicleId).state();
	}

	private void record(ToolContext context, String toolName) {
		Object trace = context.getContext().get(TRACE_KEY);
		if (trace instanceof ToolInvocationTrace invocationTrace) {
			invocationTrace.record(toolName);
		}
	}

	private String execute(
			ToolContext context,
			String toolName,
			Supplier<String> action
	) {
		long started = System.nanoTime();
		record(context, toolName);
		EvalTraceContext.TraceState trace = EvalTraceContext.current();
		String injectedFault = EvalTraceContext.consumeToolFault(toolName);
		if (injectedFault != null) {
			String message = injectedFault.equals("TOOL_TIMEOUT")
					? "tool timed out during evaluation"
					: "tool failed during evaluation";
			recordEvalToolCall(
					trace,
					toolName,
					"FAILED",
					message,
					injectedFault,
					message,
					started
			);
			return "{\"success\":false,\"code\":\""
					+ injectedFault
					+ "\",\"message\":\""
					+ message
					+ "\"}";
		}
		try {
			String result = action.get();
			recordEvalToolCall(
					trace,
					toolName,
					"SUCCEEDED",
					result,
					null,
					null,
					started
			);
			return result;
		}
		catch (RuntimeException exception) {
			recordEvalToolCall(
					trace,
					toolName,
					"FAILED",
					null,
					"TOOL_EXCEPTION",
					exception.getMessage(),
					started
			);
			throw exception;
		}
	}

	private void recordEvalToolCall(
			EvalTraceContext.TraceState trace,
			String toolName,
			String status,
			Object result,
			String errorCode,
			String errorMessage,
			long started
	) {
		if (trace == null) {
			return;
		}
		EvalTraceContext.recordToolCall(new EvalToolCall(
				trace.toolCalls().size() + 1,
				toolName,
				null,
				status,
				result,
				null,
				errorCode,
				errorMessage,
				(System.nanoTime() - started) / 1_000_000
		));
	}
}
