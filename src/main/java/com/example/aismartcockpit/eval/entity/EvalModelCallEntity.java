package com.example.aismartcockpit.eval.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "eval_model_call")
public class EvalModelCallEntity {

	@Id
	@Column(name = "id", length = 64)
	private String id;

	@Column(name = "turn_id", nullable = false, length = 64)
	private String turnId;

	@Column(name = "call_index", nullable = false)
	private int callIndex;

	@Column(name = "model_name", nullable = false, length = 128)
	private String model;

	@Column(name = "messages_json", nullable = false, columnDefinition = "LONGTEXT")
	private String messagesJson;

	@Column(name = "input_tokens", nullable = false)
	private int inputTokens;

	@Column(name = "output_tokens", nullable = false)
	private int outputTokens;

	@Column(name = "status", nullable = false, length = 32)
	private String status;

	@Column(name = "error_type", length = 128)
	private String errorType;

	@Column(name = "duration_ms", nullable = false)
	private long durationMs;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt;

	protected EvalModelCallEntity() {
	}

	public EvalModelCallEntity(
			String id,
			String turnId,
			int callIndex,
			String model,
			String messagesJson,
			int inputTokens,
			int outputTokens,
			String status,
			String errorType,
			long durationMs,
			LocalDateTime createdAt
	) {
		this.id = id;
		this.turnId = turnId;
		this.callIndex = callIndex;
		this.model = model;
		this.messagesJson = messagesJson;
		this.inputTokens = inputTokens;
		this.outputTokens = outputTokens;
		this.status = status;
		this.errorType = errorType;
		this.durationMs = durationMs;
		this.createdAt = createdAt;
	}
}
