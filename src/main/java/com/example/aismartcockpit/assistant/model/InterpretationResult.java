package com.example.aismartcockpit.assistant.model;

public record InterpretationResult(
		AgentIntent intent,
		String source
) {
}
