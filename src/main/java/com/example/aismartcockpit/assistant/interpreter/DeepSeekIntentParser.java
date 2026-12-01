package com.example.aismartcockpit.assistant.interpreter;

import com.example.aismartcockpit.assistant.model.AgentIntent;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class DeepSeekIntentParser {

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
}
