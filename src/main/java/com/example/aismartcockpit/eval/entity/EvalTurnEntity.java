package com.example.aismartcockpit.eval.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "eval_turn")
public class EvalTurnEntity {

	@Id
	@Column(name = "id", length = 64)
	private String id;

	@Column(name = "run_id", nullable = false, length = 64)
	private String runId;

	@Column(name = "session_id", nullable = false, length = 64)
	private String sessionId;

	@Column(name = "turn_index", nullable = false)
	private int turnIndex;

	@Column(name = "query_text", nullable = false, columnDefinition = "LONGTEXT")
	private String query;

	@Column(name = "reply_text", nullable = false, columnDefinition = "LONGTEXT")
	private String reply;

	@Column(name = "spoken_text", nullable = false, columnDefinition = "LONGTEXT")
	private String spokenText;

	@Column(name = "status", nullable = false, length = 32)
	private String status;

	@Column(name = "interpreter", length = 64)
	private String interpreter;

	@Column(name = "faults_json", columnDefinition = "LONGTEXT")
	private String faultsJson;

	@Column(name = "tool_calls_json", columnDefinition = "LONGTEXT")
	private String toolCallsJson;

	@Column(name = "model_calls_json", columnDefinition = "LONGTEXT")
	private String modelCallsJson;

	@Column(name = "messages_json", columnDefinition = "LONGTEXT")
	private String messagesJson;

	@Column(name = "response_json", nullable = false, columnDefinition = "LONGTEXT")
	private String responseJson;

	@Column(name = "llm_call_count", nullable = false)
	private int llmCallCount;

	@Column(name = "input_tokens", nullable = false)
	private int inputTokens;

	@Column(name = "output_tokens", nullable = false)
	private int outputTokens;

	@Column(name = "duration_ms", nullable = false)
	private long durationMs;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt;

	protected EvalTurnEntity() {
	}

	public EvalTurnEntity(
			String id,
			String runId,
			String sessionId,
			int turnIndex,
			String query,
			String reply,
			String spokenText,
			String status,
			String interpreter,
			String faultsJson,
			String toolCallsJson,
			String modelCallsJson,
			String messagesJson,
			String responseJson,
			int llmCallCount,
			int inputTokens,
			int outputTokens,
			long durationMs,
			LocalDateTime createdAt
	) {
		this.id = id;
		this.runId = runId;
		this.sessionId = sessionId;
		this.turnIndex = turnIndex;
		this.query = query;
		this.reply = reply;
		this.spokenText = spokenText;
		this.status = status;
		this.interpreter = interpreter;
		this.faultsJson = faultsJson;
		this.toolCallsJson = toolCallsJson;
		this.modelCallsJson = modelCallsJson;
		this.messagesJson = messagesJson;
		this.responseJson = responseJson;
		this.llmCallCount = llmCallCount;
		this.inputTokens = inputTokens;
		this.outputTokens = outputTokens;
		this.durationMs = durationMs;
		this.createdAt = createdAt;
	}

	public String getId() {
		return id;
	}

	public String getResponseJson() {
		return responseJson;
	}
}
