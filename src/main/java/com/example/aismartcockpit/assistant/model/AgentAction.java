package com.example.aismartcockpit.assistant.model;

import tools.jackson.databind.JsonNode;

public record AgentAction(
		String tool,
		JsonNode parameters
) {
}
