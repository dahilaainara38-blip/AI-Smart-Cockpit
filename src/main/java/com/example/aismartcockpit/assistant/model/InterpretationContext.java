package com.example.aismartcockpit.assistant.model;

import tools.jackson.databind.JsonNode;

import java.util.List;

public record InterpretationContext(
		String message,
		int currentTemperature,
		List<ConversationTurn> recentMessages,
		String pendingTool,
		JsonNode pendingParameters
) {
}
