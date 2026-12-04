package com.example.aismartcockpit.assistant.interpreter;

import com.example.aismartcockpit.assistant.model.AgentAction;
import com.example.aismartcockpit.assistant.model.AgentIntent;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Component
public class DeepSeekIntentParser {

	private static final Set<String> ALLOWED_TOOLS = Set.of(
			"set_climate_power",
			"set_climate_temperature",
			"set_seat_ventilation",
			"set_window_position",
			"set_ambient_light",
			"set_door_lock",
			"set_climate_mode",
			"set_climate_fan_level",
			"set_air_care_mode",
			"set_volume",
			"set_media_playback"
	);

	private final ObjectMapper objectMapper;

	public DeepSeekIntentParser(ObjectMapper objectMapper) {
		this.objectMapper = objectMapper;
	}

	public AgentIntent parse(String content) {
		if (content == null || content.isBlank()) {
			throw new IllegalStateException("DeepSeek returned an empty response");
		}

		int start = content.indexOf('{');
		int end = content.lastIndexOf('}');
		if (start < 0 || end < start) {
			throw new IllegalStateException("DeepSeek did not return a JSON object");
		}

		JsonNode json = objectMapper.readTree(content.substring(start, end + 1));
		String action = json.path("action").asString("");
		if ("EXECUTE_VEHICLE_ACTIONS".equals(action)
				|| "PROPOSE_VEHICLE_ACTIONS".equals(action)) {
			List<AgentAction> actions = parseActions(json.get("actions"));
			if (actions.isEmpty()) {
				return AgentIntent.unsupported();
			}
			return "PROPOSE_VEHICLE_ACTIONS".equals(action)
					? AgentIntent.proposeActions(actions)
					: AgentIntent.executeActions(actions);
		}
		if (!"SET_CLIMATE_TEMPERATURE".equals(action)
				&& !"PROPOSE_CLIMATE_TEMPERATURE".equals(action)) {
			return AgentIntent.unsupported();
		}

		JsonNode temperature = json.get("temperature");
		if (temperature != null && temperature.isIntegralNumber()) {
			return "PROPOSE_CLIMATE_TEMPERATURE".equals(action)
					? AgentIntent.proposeAbsoluteTemperature(temperature.asInt())
					: AgentIntent.absoluteTemperature(temperature.asInt());
		}

		JsonNode delta = json.get("delta");
		if (delta != null && delta.isIntegralNumber()) {
			return "PROPOSE_CLIMATE_TEMPERATURE".equals(action)
					? AgentIntent.proposeRelativeTemperature(delta.asInt())
					: AgentIntent.relativeTemperature(delta.asInt());
		}

		throw new IllegalStateException("DeepSeek response has no temperature or delta");
	}

	private List<AgentAction> parseActions(JsonNode actionsNode) {
		if (actionsNode == null || !actionsNode.isArray()) {
			throw new IllegalStateException("DeepSeek response has no actions");
		}
		if (actionsNode.size() == 0) {
			return List.of();
		}

		List<AgentAction> actions = new ArrayList<>();
		for (int index = 0; index < actionsNode.size(); index++) {
			JsonNode actionNode = actionsNode.get(index);
			String tool = actionNode.path("tool").asString("");
			JsonNode parameters = actionNode.get("parameters");
			if (!ALLOWED_TOOLS.contains(tool)
					|| parameters == null
					|| !parameters.isObject()) {
				throw new IllegalStateException(
						"invalid or unsupported tool action at index " + index
				);
			}
			actions.add(new AgentAction(tool, parameters));
		}
		return actions;
	}
}
