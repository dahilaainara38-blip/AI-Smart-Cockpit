package com.example.aismartcockpit.speech.realtime;

public record RealtimeSpeechEvent(
		String type,
		String text,
		String message,
		String taskId,
		Double confidence,
		Integer index
) {

	public static RealtimeSpeechEvent ready(String taskId) {
		return new RealtimeSpeechEvent(
				"READY",
				null,
				null,
				taskId,
				null,
				null
		);
	}

	public static RealtimeSpeechEvent partial(
			String taskId,
			String text,
			Integer index
	) {
		return new RealtimeSpeechEvent(
				"PARTIAL",
				text,
				null,
				taskId,
				null,
				index
		);
	}

	public static RealtimeSpeechEvent sentence(
			String taskId,
			String text,
			Double confidence,
			Integer index
	) {
		return new RealtimeSpeechEvent(
				"SENTENCE",
				text,
				null,
				taskId,
				confidence,
				index
		);
	}

	public static RealtimeSpeechEvent completed(String taskId, String text) {
		return new RealtimeSpeechEvent(
				"COMPLETED",
				text,
				null,
				taskId,
				null,
				null
		);
	}

	public static RealtimeSpeechEvent error(String message) {
		return new RealtimeSpeechEvent(
				"ERROR",
				null,
				message,
				null,
				null,
				null
		);
	}
}
