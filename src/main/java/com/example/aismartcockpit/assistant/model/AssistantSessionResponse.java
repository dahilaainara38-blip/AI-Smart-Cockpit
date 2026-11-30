package com.example.aismartcockpit.assistant.model;

import java.time.LocalDateTime;

public record AssistantSessionResponse(
		String sessionId,
		String vehicleId,
		String sessionName,
		LocalDateTime createdAt
) {
}
