package com.example.aismartcockpit.memory.entity;

import com.example.aismartcockpit.memory.model.MemoryAction;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "memory_change_log")
public class MemoryChangeLogEntity {

	@Id
	@Column(name = "id", length = 64)
	private String id;

	@Column(name = "memory_id", nullable = false, length = 64)
	private String memoryId;

	@Column(name = "user_id", nullable = false, length = 64)
	private String userId;

	@Enumerated(EnumType.STRING)
	@Column(name = "action", nullable = false, length = 32)
	private MemoryAction action;

	@Column(name = "before_json", columnDefinition = "LONGTEXT")
	private String beforeJson;

	@Column(name = "after_json", columnDefinition = "LONGTEXT")
	private String afterJson;

	@Column(name = "actor", nullable = false, length = 64)
	private String actor;

	@Column(name = "reason", length = 512)
	private String reason;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt;

	protected MemoryChangeLogEntity() {
	}

	public MemoryChangeLogEntity(
			String memoryId,
			String userId,
			MemoryAction action,
			String beforeJson,
			String afterJson,
			String actor,
			String reason
	) {
		this.id = "MEMLOG-" + UUID.randomUUID();
		this.memoryId = memoryId;
		this.userId = userId;
		this.action = action;
		this.beforeJson = beforeJson;
		this.afterJson = afterJson;
		this.actor = actor;
		this.reason = reason;
		this.createdAt = LocalDateTime.now();
	}

	public String getId() {
		return id;
	}

	public String getMemoryId() {
		return memoryId;
	}

	public String getUserId() {
		return userId;
	}

	public MemoryAction getAction() {
		return action;
	}

	public String getBeforeJson() {
		return beforeJson;
	}

	public String getAfterJson() {
		return afterJson;
	}

	public String getActor() {
		return actor;
	}

	public String getReason() {
		return reason;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}
}
