package com.example.aismartcockpit.assistant.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "assistant_session")
public class AssistantSessionEntity {

	@Id
	@Column(name = "id", length = 64)
	private String id;

	@Column(name = "user_id", nullable = false, length = 64)
	private String userId;

	@Column(name = "vehicle_id", nullable = false, length = 32)
	private String vehicleId;

	@Column(name = "session_name", nullable = false, length = 128)
	private String sessionName;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt;

	protected AssistantSessionEntity() {
	}

	public AssistantSessionEntity(String userId, String vehicleId) {
		this.id = "SES-" + UUID.randomUUID();
		this.userId = userId;
		this.vehicleId = vehicleId;
		this.sessionName = "Cockpit session";
		this.createdAt = LocalDateTime.now();
	}

	public String getId() {
		return id;
	}

	public String getUserId() {
		return userId;
	}

	public String getVehicleId() {
		return vehicleId;
	}

	public String getSessionName() {
		return sessionName;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}
}
