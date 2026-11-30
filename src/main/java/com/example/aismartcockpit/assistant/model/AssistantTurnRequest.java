package com.example.aismartcockpit.assistant.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AssistantTurnRequest(
		@NotBlank @Size(max = 500) String message,
		String sessionId
) {
}
