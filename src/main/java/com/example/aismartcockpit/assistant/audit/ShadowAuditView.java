package com.example.aismartcockpit.assistant.audit;

import java.time.LocalDateTime;

public record ShadowAuditView(
		String auditId,
		String sessionId,
		String userMessage,
		String interpreter,
		String intentType,
		String selectedActionsJson,
		String executedCommandIdsJson,
		String riskLevel,
		String status,
		String verdict,
		Double confidence,
		String reason,
		String suggestedIntentJson,
		String modelName,
		Long durationMs,
		String errorMessage,
		LocalDateTime createdAt,
		LocalDateTime completedAt
) {

	public static ShadowAuditView from(AssistantShadowAuditEntity entity) {
		return new ShadowAuditView(
				entity.getAuditId(),
				entity.getSessionId(),
				entity.getUserMessage(),
				entity.getInterpreter(),
				entity.getIntentType(),
				entity.getSelectedActionsJson(),
				entity.getExecutedCommandIdsJson(),
				entity.getRiskLevel(),
				entity.getStatus(),
				entity.getVerdict(),
				entity.getConfidence(),
				entity.getReason(),
				entity.getSuggestedIntentJson(),
				entity.getModelName(),
				entity.getDurationMs(),
				entity.getErrorMessage(),
				entity.getCreatedAt(),
				entity.getCompletedAt()
		);
	}
}
