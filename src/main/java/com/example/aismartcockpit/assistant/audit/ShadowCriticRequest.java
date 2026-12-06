package com.example.aismartcockpit.assistant.audit;

public record ShadowCriticRequest(
		String userMessage,
		String recentConversation,
		String interpreter,
		String intentType,
		String selectedActionsJson,
		String reply,
		String sessionState
) {
}
