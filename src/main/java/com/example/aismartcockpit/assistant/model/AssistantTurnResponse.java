package com.example.aismartcockpit.assistant.model;

import com.example.aismartcockpit.command.model.CommandExecutionResult;
import com.example.aismartcockpit.domain.model.DomainCard;

import java.util.List;

public record AssistantTurnResponse(
		String sessionId,
		String reply,
		String spokenText,
		String interpreter,
		AgentIntent intent,
		String toolName,
		CommandExecutionResult command,
		List<CommandExecutionResult> commands,
		List<DomainCard> cards,
		String sessionState
) {
}
