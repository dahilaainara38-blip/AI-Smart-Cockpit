package com.example.aismartcockpit.memory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.LocalDateTime;

@Entity
@Table(name = "assistant_session_summary")
public class AssistantSessionSummaryEntity {

	@Id
	@Column(name = "session_id", length = 64)
	private String sessionId;

	@Column(name = "summary_json", nullable = false, columnDefinition = "LONGTEXT")
	private String summaryJson;

	@Column(name = "through_message_id", length = 64)
	private String throughMessageId;

	@Column(name = "through_turn", nullable = false)
	private int throughTurn;

	@Column(name = "summary_tokens", nullable = false)
	private int summaryTokens;

	@Version
	@Column(name = "version", nullable = false)
	private long version;

	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;

	protected AssistantSessionSummaryEntity() {
	}

	public AssistantSessionSummaryEntity(
			String sessionId,
			String summaryJson,
			String throughMessageId,
			int throughTurn,
			int summaryTokens
	) {
		this.sessionId = sessionId;
		this.summaryJson = summaryJson;
		this.throughMessageId = throughMessageId;
		this.throughTurn = throughTurn;
		this.summaryTokens = summaryTokens;
		this.updatedAt = LocalDateTime.now();
	}

	public void update(
			String summaryJson,
			String throughMessageId,
			int throughTurn,
			int summaryTokens
	) {
		this.summaryJson = summaryJson;
		this.throughMessageId = throughMessageId;
		this.throughTurn = throughTurn;
		this.summaryTokens = summaryTokens;
		this.updatedAt = LocalDateTime.now();
	}

	public String getSessionId() {
		return sessionId;
	}

	public String getSummaryJson() {
		return summaryJson;
	}

	public String getThroughMessageId() {
		return throughMessageId;
	}

	public int getThroughTurn() {
		return throughTurn;
	}

	public int getSummaryTokens() {
		return summaryTokens;
	}

	public long getVersion() {
		return version;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}
}
