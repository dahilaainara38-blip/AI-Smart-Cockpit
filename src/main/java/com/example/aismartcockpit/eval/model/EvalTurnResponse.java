package com.example.aismartcockpit.eval.model;

import com.example.aismartcockpit.assistant.model.AgentIntent;
import com.example.aismartcockpit.domain.model.DomainCard;
import com.example.aismartcockpit.vehicle.model.VehicleStatusResponse;

import java.time.LocalDateTime;
import java.util.List;

public record EvalTurnResponse(
		String turnId,
		String runId,
		String sessionId,
		int turn,
		String query,
		String reply,
		String spokenText,
		String status,
		String interpreter,
		AgentIntent intent,
		List<EvalToolCall> toolCalls,
		List<EvalModelCall> modelCalls,
		int llmCallCount,
		int inputTokens,
		int outputTokens,
		List<EvalFaultConfig> faultsApplied,
		List<DomainCard> cards,
		VehicleStatusResponse vehicle,
		long durationMs,
		LocalDateTime occurredAt
) {
}
