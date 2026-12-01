package com.example.aismartcockpit.speech.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SpeechSynthesisRequest(
		@NotBlank(message = "text is required")
		@Size(max = 500, message = "text must not exceed 500 characters")
		String text
) {
}
