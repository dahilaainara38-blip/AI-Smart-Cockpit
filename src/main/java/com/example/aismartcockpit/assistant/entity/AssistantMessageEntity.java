package com.example.aismartcockpit.assistant.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "assistant_message")
public class AssistantMessageEntity {

	@Id
	@Column(name = "id", length = 64)
	private String id;

	@Column(name = "session_id", nullable = false, length = 64)
	private String sessionId;

	@Column(name = "message_role", nullable = false, length = 16)
	private String messageRole;

	@Column(name = "content", nullable = false, columnDefinition = "LONGTEXT")
	private String content;

	@Column(name = "message_type", nullable = false, length = 32)
	private String messageType;

	@Column(name = "tool_name", length = 64)
	private String toolName;

	@Column(name = "command_id", length = 64)
	private String commandId;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt;

	protected AssistantMessageEntity() {
	}

	public AssistantMessageEntity(
			String sessionId,
			String messageRole,
			String content,
			String messageType,
			String toolName,
			String commandId
	) {
		this.id = "MSG-" + UUID.randomUUID();
		this.sessionId = sessionId;
		this.messageRole = messageRole;
		this.content = content;
		this.messageType = messageType;
		this.toolName = toolName;
		this.commandId = commandId;
		this.createdAt = LocalDateTime.now();
	}

	public String getId() {
		return id;
	}

	public String getSessionId() {
		return sessionId;
	}

	public String getMessageRole() {
		return messageRole;
	}

	public String getContent() {
		return content;
	}

	public String getMessageType() {
		return messageType;
	}

	public String getToolName() {
		return toolName;
	}

	public String getCommandId() {
		return commandId;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}
}
