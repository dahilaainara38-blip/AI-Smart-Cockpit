package com.example.aismartcockpit.memory.entity;

import com.example.aismartcockpit.memory.model.MemorySource;
import com.example.aismartcockpit.memory.model.MemoryStatus;
import com.example.aismartcockpit.memory.model.MemoryType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "user_memory")
public class UserMemoryEntity {

	@Id
	@Column(name = "id", length = 64)
	private String id;

	@Column(name = "user_id", nullable = false, length = 64)
	private String userId;

	@Column(name = "vehicle_id", nullable = false, length = 32)
	private String vehicleId;

	@Enumerated(EnumType.STRING)
	@Column(name = "memory_type", nullable = false, length = 32)
	private MemoryType memoryType;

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
	private MemoryStatus status;

	@Column(name = "source_session_id", length = 64)
	private String sourceSessionId;

	@Column(name = "source_message_id", length = 64)
	private String sourceMessageId;

	@Version
	@Column(name = "version", nullable = false)
	private long version;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt;

	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;

	@Column(name = "expires_at")
	private LocalDateTime expiresAt;

	protected UserMemoryEntity() {
	}

	public UserMemoryEntity(
			String userId,
			String vehicleId,
			String memoryKey,
			String valueJson,
			MemorySource source,
			BigDecimal confidence,
			MemoryStatus status,
			String sourceSessionId,
			String sourceMessageId,
			LocalDateTime expiresAt
	) {
		this.id = "MEM-" + UUID.randomUUID();
		this.userId = userId;
		this.vehicleId = vehicleId;
		this.memoryType = MemoryType.PREFERENCE;
		this.memoryKey = memoryKey;
		this.valueJson = valueJson;
		this.source = source;
		this.confidence = confidence;
		this.status = status;
		this.sourceSessionId = sourceSessionId;
		this.sourceMessageId = sourceMessageId;
		this.expiresAt = expiresAt;
		this.createdAt = LocalDateTime.now();
		this.updatedAt = this.createdAt;
	}

	public void replaceValue(
			String valueJson,
			MemorySource source,
			BigDecimal confidence,
			MemoryStatus status,
			String sourceSessionId,
			String sourceMessageId
	) {
		this.valueJson = valueJson;
		this.source = source;
		this.confidence = confidence;
		this.status = status;
		this.sourceSessionId = sourceSessionId;
		this.sourceMessageId = sourceMessageId;
		this.updatedAt = LocalDateTime.now();
	}

	public void confirm() {
		this.status = MemoryStatus.ACTIVE;
		this.updatedAt = LocalDateTime.now();
	}

	public void reject() {
		this.status = MemoryStatus.REJECTED;
		this.updatedAt = LocalDateTime.now();
	}

	public void expire(LocalDateTime now) {
		this.status = MemoryStatus.EXPIRED;
		this.updatedAt = now;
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

	public MemoryType getMemoryType() {
		return memoryType;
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

	public MemoryStatus getStatus() {
		return status;
	}

	public String getSourceSessionId() {
		return sourceSessionId;
	}

	public String getSourceMessageId() {
		return sourceMessageId;
	}

	public long getVersion() {
		return version;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}

	public LocalDateTime getExpiresAt() {
		return expiresAt;
	}
}
