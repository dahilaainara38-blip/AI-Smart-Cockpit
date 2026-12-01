package com.example.aismartcockpit.speech.model;

public record SpeechSynthesisResponse(
		String requestId,
		String provider,
		String status,
		String text,
		String format,
		String audioUrl,
		String audioBase64
) {
}
