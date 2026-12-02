package com.example.aismartcockpit.eval.model;

import java.util.List;

public record EvalModelCall(
		int callIndex,
		String model,
		List<EvalMessage> messages,
		Integer inputTokens,
		Integer outputTokens,
		String status,
		String errorType,
		long durationMs
) {
}
