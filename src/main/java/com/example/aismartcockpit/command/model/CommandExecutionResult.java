package com.example.aismartcockpit.command.model;

import com.example.aismartcockpit.device.model.VehicleState;

import java.time.LocalDateTime;

public record CommandExecutionResult(
		String commandId,
		String vehicleId,
		CommandType commandType,
		CommandStatus status,
		VehicleState state,
		long stateVersion,
		String message,
		LocalDateTime createdAt,
		LocalDateTime completedAt
) {
}
