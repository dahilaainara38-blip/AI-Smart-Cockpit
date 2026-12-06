package com.example.aismartcockpit.assistant.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "assistant_shadow_audit")
public class AssistantShadowAuditEntity {

	@Id
	@Column(name = "audit_id", length = 64)
	private String auditId;

	@Column(name = "session_id", nullable = false, length = 64)
	private String sessionId;

	@Column(name = "user_message", nullable = false, columnDefinition = "LONGTEXT")
	private String userMessage;

	@Column(name = "interpreter", length = 64)
	private String interpreter;

	@Column(name = "intent_type", length = 64)
	private String intentType;

	@Column(name = "selected_actions_json", columnDefinition = "LONGTEXT")
	private String selectedActionsJson;

	@Column(name = "executed_command_ids_json", columnDefinition = "LONGTEXT")
	private String executedCommandIdsJson;

	@Column(name = "risk_level", nullable = false, length = 16)
	private String riskLevel;

	@Column(name = "status", nullable = false, length = 32)
	private String status;

	@Column(name = "verdict", length = 32)
	private String verdict;

	@Column(name = "confidence")
	private Double confidence;

	@Column(name = "reason", length = 1000)
	private String reason;

	@Column(name = "suggested_intent_json", columnDefinition = "LONGTEXT")
	private String suggestedIntentJson;

	@Column(name = "model_name", length = 128)
	private String modelName;

	@Column(name = "duration_ms")
	private Long durationMs;

	@Column(name = "error_message", length = 512)
	private String errorMessage;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt;

	@Column(name = "completed_at")
	private LocalDateTime completedAt;

	protected AssistantShadowAuditEntity() {
	}

	public AssistantShadowAuditEntity(
			String sessionId,
			String userMessage,
			String interpreter,
			String intentType,
			String selectedActionsJson,
			String executedCommandIdsJson,
			String riskLevel,
			String modelName
	) {
		this.auditId = "AUD-" + UUID.randomUUID();
		this.sessionId = sessionId;
		this.userMessage = userMessage;
		this.interpreter = interpreter;
		this.intentType = intentType;
		this.selectedActionsJson = selectedActionsJson;
		this.executedCommandIdsJson = executedCommandIdsJson;
		this.riskLevel = riskLevel;
		this.status = "PENDING";
		this.modelName = modelName;
		this.createdAt = LocalDateTime.now();
	}

	public void complete(
			ShadowCriticResult result,
			long durationMs
	) {
		this.status = "COMPLETED";
		this.verdict = result.verdict();
		this.confidence = result.confidence();
		this.reason = truncate(result.reason(), 1000);
		this.suggestedIntentJson = result.suggestedIntentJson();
		this.durationMs = durationMs;
		this.completedAt = LocalDateTime.now();
	}

	public void fail(String message, long durationMs) {
		this.status = "FAILED";
		this.errorMessage = truncate(message, 512);
		this.durationMs = durationMs;
		this.completedAt = LocalDateTime.now();
	}

	private String truncate(String value, int maxLength) {
		if (value == null || value.length() <= maxLength) {
			return value;
		}
		return value.substring(0, maxLength);
	}

	public String getAuditId() {
		return auditId;
	}

	public String getSessionId() {
		return sessionId;
	}

	public String getUserMessage() {
		return userMessage;
	}

	public String getInterpreter() {
		return interpreter;
	}

	public String getIntentType() {
		return intentType;
	}

	public String getSelectedActionsJson() {
		return selectedActionsJson;
	}

	public String getExecutedCommandIdsJson() {
		return executedCommandIdsJson;
	}

	public String getRiskLevel() {
		return riskLevel;
	}

	public String getStatus() {
		return status;
	}

	public String getVerdict() {
		return verdict;
	}

	public Double getConfidence() {
		return confidence;
	}

	public String getReason() {
		return reason;
	}

	public String getSuggestedIntentJson() {
		return suggestedIntentJson;
	}

	public String getModelName() {
		return modelName;
	}

	public Long getDurationMs() {
		return durationMs;
	}

	public String getErrorMessage() {
		return errorMessage;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public LocalDateTime getCompletedAt() {
		return completedAt;
	}
}
