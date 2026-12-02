package com.example.aismartcockpit.eval.model;

public record EvalToolCall(
		int index,
		String name,
		Object arguments,
		String status,
		Object result,
		String commandId,
		String errorCode,
		String errorMessage,
		long durationMs
) {
}
