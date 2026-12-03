package com.example.aismartcockpit.memory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_memory_settings")
public class UserMemorySettingsEntity {

	@Id
	@Column(name = "user_id", length = 64)
	private String userId;

	@Column(name = "extraction_enabled", nullable = false)
	private boolean extractionEnabled;

	@Column(name = "retrieval_enabled", nullable = false)
	private boolean retrievalEnabled;

	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;

	protected UserMemorySettingsEntity() {
	}

	public UserMemorySettingsEntity(String userId) {
		this.userId = userId;
		this.extractionEnabled = true;
		this.retrievalEnabled = true;
		this.updatedAt = LocalDateTime.now();
	}

	public void update(boolean extractionEnabled, boolean retrievalEnabled) {
		this.extractionEnabled = extractionEnabled;
		this.retrievalEnabled = retrievalEnabled;
		this.updatedAt = LocalDateTime.now();
	}

	public String getUserId() {
		return userId;
	}

	public boolean isExtractionEnabled() {
		return extractionEnabled;
	}

	public boolean isRetrievalEnabled() {
		return retrievalEnabled;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}
}
