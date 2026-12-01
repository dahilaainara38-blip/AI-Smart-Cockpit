package com.example.aismartcockpit.websocket;

import com.example.aismartcockpit.command.model.CommandExecutionResult;

public record VehicleCommandCompletedEvent(
		CommandExecutionResult command
) {
}
