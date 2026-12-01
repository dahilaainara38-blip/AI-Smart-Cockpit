package com.example.aismartcockpit.assistant.agent;

import com.example.aismartcockpit.assistant.interpreter.DeepSeekConfiguredCondition;
import com.example.aismartcockpit.assistant.interpreter.DeepSeekIntentParser;
import com.example.aismartcockpit.assistant.model.AgentIntent;
import com.example.aismartcockpit.assistant.model.InterpretationContext;
import com.example.aismartcockpit.assistant.model.InterpretationResult;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Conditional;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@Conditional(DeepSeekConfiguredCondition.class)
public class DynamicVehicleInspectionAgent {

	private static final String SYSTEM_PROMPT = """
			You are a smart-cockpit inspection and planning agent.
			Before proposing any changes, call at least one provided read-only vehicle tool.
			Never claim a vehicle change was executed: you can only inspect and propose.
			For a request to inspect and suggest comfort adjustments, always propose
			between 1 and 3 safe comfort actions based on the real vehicle state.
			Return unsupported only when the request is unrelated to vehicle comfort
			or no valid adjustment exists.

			After inspection, return JSON only:
			{"action":"PROPOSE_VEHICLE_ACTIONS","actions":[{"tool":"set_climate_temperature","parameters":{"temperature":24}}]}
			or
			{"action":"PROPOSE_VEHICLE_ACTIONS","actions":[{"tool":"set_climate_power","parameters":{"power":true}},{"tool":"set_seat_ventilation","parameters":{"level":1}}]}
			or
			{"action":"UNSUPPORTED","actions":[]}

			Allowed write tools in the proposed plan:
			set_climate_power: {"power": boolean}
			set_climate_temperature: {"temperature": integer}
			set_seat_ventilation: {"level": 0..3}
			set_window_position: {"position":"ALL|FRONT_LEFT|FRONT_RIGHT|REAR_LEFT|REAR_RIGHT","percent":0..100}
			set_ambient_light: combination of power, #RRGGBB color, brightness 0..100
			set_door_lock: {"locked": boolean}

			Return at most 5 actions. Door unlock must be included only as a proposal.
			Do not answer in natural language and do not use Markdown.
			""";

	private final ChatClient chatClient;
	private final VehicleReadTools readTools;
	private final DeepSeekIntentParser parser;

	public DynamicVehicleInspectionAgent(
			ChatClient.Builder chatClientBuilder,
			VehicleReadTools readTools,
			DeepSeekIntentParser parser
	) {
		this.chatClient = chatClientBuilder.defaultSystem(SYSTEM_PROMPT).build();
		this.readTools = readTools;
		this.parser = parser;
	}

	public InterpretationResult interpret(
			InterpretationContext context,
			String vehicleId
	) {
		ToolInvocationTrace trace = new ToolInvocationTrace();
		String content = chatClient.prompt()
				.user(context.message())
				.tools(readTools)
				.toolContext(Map.of(
						"vehicleId", vehicleId,
						"toolInvocationTrace", trace
				))
				.call()
				.content();
		AgentIntent intent = parser.parse(content);
		return new InterpretationResult(
				intent,
				trace.hasToolCalls() ? "DEEPSEEK_TOOL_CALL" : "DEEPSEEK_DYNAMIC"
		);
	}
}
