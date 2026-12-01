package com.example.aismartcockpit.assistant.entity;

import com.example.aismartcockpit.assistant.model.AssistantSessionState;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "assistant_session_context")
public class AssistantSessionContextEntity {

	@Id
	@Column(name = "session_id", length = 64)
	private String sessionId;

	@Enumerated(EnumType.STRING)
	@Column(name = "state", nullable = false, length = 32)
	private AssistantSessionState state;

	@Column(name = "pending_tool", length = 64)
	private String pendingTool;

	@Column(name = "pending_parameters_json", columnDefinition = "LONGTEXT")
	private String pendingParametersJson;

	@Column(name = "pending_expires_at")
	private LocalDateTime pendingExpiresAt;

	@Column(name = "last_command_id", length = 64)
	private String lastCommandId;

	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;

	protected AssistantSessionContextEntity() {
	}

	public AssistantSessionContextEntity(String sessionId) {
		this.sessionId = sessionId;
		this.state = AssistantSessionState.IDLE;
		this.updatedAt = LocalDateTime.now();
	}

	public void awaitConfirmation(
			String tool,
			String parametersJson,
			LocalDateTime expiresAt
	) {
		this.state = AssistantSessionState.AWAITING_CONFIRMATION;
		this.pendingTool = tool;
		this.pendingParametersJson = parametersJson;
		this.pendingExpiresAt = expiresAt;
		this.updatedAt = LocalDateTime.now();
	}

	public void clearPending() {
		this.state = AssistantSessionState.IDLE;
		this.pendingTool = null;
		this.pendingParametersJson = null;
		this.pendingExpiresAt = null;
		this.updatedAt = LocalDateTime.now();
	}

	public void recordCommand(String commandId) {
		this.lastCommandId = commandId;
		this.updatedAt = LocalDateTime.now();
	}

	public boolean hasPendingAction() {
		return state == AssistantSessionState.AWAITING_CONFIRMATION
				&& pendingTool != null
				&& pendingParametersJson != null;
	}

	public boolean pendingExpired(LocalDateTime now) {
		return pendingExpiresAt == null || !pendingExpiresAt.isAfter(now);
	}

	public String getSessionId() {
		return sessionId;
	}

	public AssistantSessionState getState() {
		return state;
	}

	public String getPendingTool() {
		return pendingTool;
	}

	public String getPendingParametersJson() {
		return pendingParametersJson;
	}

	public LocalDateTime getPendingExpiresAt() {
		return pendingExpiresAt;
	}

	public String getLastCommandId() {
		return lastCommandId;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}
}
