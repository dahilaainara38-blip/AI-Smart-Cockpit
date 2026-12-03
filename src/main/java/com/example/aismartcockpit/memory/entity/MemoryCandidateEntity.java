package com.example.aismartcockpit.memory.entity;

import com.example.aismartcockpit.memory.model.CandidateStatus;
import com.example.aismartcockpit.memory.model.MemorySource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "memory_candidate")
public class MemoryCandidateEntity {

	@Id
	@Column(name = "id", length = 64)
	private String id;

	@Column(name = "user_id", nullable = false, length = 64)
	private String userId;

	@Column(name = "vehicle_id", nullable = false, length = 32)
	private String vehicleId;

	@Column(name = "memory_key", nullable = false, length = 128)
	private String memoryKey;

	@Column(name = "memory_value_json", nullable = false, columnDefinition = "LONGTEXT")
	private String valueJson;

	@Enumerated(EnumType.STRING)
	@Column(name = "source", nullable = false, length = 32)
	private MemorySource source;

	@Column(name = "confidence", nullable = false, precision = 5, scale = 4)
	private BigDecimal confidence;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 32)
	private CandidateStatus status;

	@Column(name = "source_session_id", length = 64)
	private String sourceSessionId;

	@Column(name = "source_message_id", length = 64)
	private String sourceMessageId;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt;

	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;

	protected MemoryCandidateEntity() {
	}

	public MemoryCandidateEntity(
			String userId,
			String vehicleId,
			String memoryKey,
			String valueJson,
			MemorySource source,
			BigDecimal confidence,
			String sourceSessionId,
			String sourceMessageId
	) {
		this.id = "MEMC-" + UUID.randomUUID();
		this.userId = userId;
		this.vehicleId = vehicleId;
		this.memoryKey = memoryKey;
		this.valueJson = valueJson;
		this.source = source;
		this.confidence = confidence;
		this.status = CandidateStatus.PENDING;
		this.sourceSessionId = sourceSessionId;
		this.sourceMessageId = sourceMessageId;
		this.createdAt = LocalDateTime.now();
		this.updatedAt = this.createdAt;
	}

	public void approve() {
		this.status = CandidateStatus.APPROVED;
		this.updatedAt = LocalDateTime.now();
	}

	public void reject() {
		this.status = CandidateStatus.REJECTED;
		this.updatedAt = LocalDateTime.now();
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

	public String getMemoryKey() {
		return memoryKey;
	}

	public String getValueJson() {
		return valueJson;
	}

	public MemorySource getSource() {
		return source;
	}

	public BigDecimal getConfidence() {
		return confidence;
	}

	public CandidateStatus getStatus() {
		return status;
	}

	public String getSourceSessionId() {
		return sourceSessionId;
	}

	public String getSourceMessageId() {
		return sourceMessageId;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}
}
