package com.example.aismartcockpit.assistant.model;

import com.example.aismartcockpit.command.model.CommandExecutionResult;

public record AssistantTurnResponse(
		String sessionId,
		String reply,
		String interpreter,
		AgentIntent intent,
		String toolName,
		CommandExecutionResult command,
		String sessionState
) {
}
