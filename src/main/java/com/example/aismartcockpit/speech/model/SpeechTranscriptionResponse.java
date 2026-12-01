package com.example.aismartcockpit.speech.model;

public record SpeechTranscriptionResponse(
		String requestId,
		String provider,
		String status,
		String transcript,
		Double confidence,
		long audioBytes
) {
}
