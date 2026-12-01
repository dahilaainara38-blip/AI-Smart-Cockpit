package com.example.aismartcockpit.assistant.agent;

import com.example.aismartcockpit.device.model.VehicleState;
import com.example.aismartcockpit.vehicle.service.VehicleControlService;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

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
		record(context, "get_vehicle_status");
		VehicleState state = state(context);
		return objectMapper.writeValueAsString(state);
	}

	@Tool(description = "Get the current climate power, temperature, fan level and mode")
	public String getClimateStatus(ToolContext context) {
		record(context, "get_climate_status");
		return objectMapper.writeValueAsString(state(context).climate());
	}

	@Tool(description = "Get the current seat ventilation and heating levels")
	public String getSeatStatus(ToolContext context) {
		record(context, "get_seat_status");
		return objectMapper.writeValueAsString(state(context).seat());
	}

	@Tool(description = "Get the current opening percentage of each window")
	public String getWindowStatus(ToolContext context) {
		record(context, "get_window_status");
		return objectMapper.writeValueAsString(state(context).windows());
	}

	@Tool(description = "Get the current ambient light power, color and brightness")
	public String getAmbientLightStatus(ToolContext context) {
		record(context, "get_ambient_light_status");
		return objectMapper.writeValueAsString(state(context).ambientLight());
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
}
