package com.example.aismartcockpit.assistant.audit;

import java.util.Set;

public record ShadowCriticResult(
		String verdict,
		double confidence,
		String reason,
		String suggestedIntentJson
) {

	private static final Set<String> ALLOWED_VERDICTS = Set.of(
			"MATCH",
			"POSSIBLE_MISMATCH",
			"UNSAFE",
			"UNCERTAIN"
	);

	public ShadowCriticResult {
		if (!ALLOWED_VERDICTS.contains(verdict)) {
			throw new IllegalArgumentException(
					"unsupported shadow critic verdict: " + verdict
			);
		}
		confidence = Math.max(0.0, Math.min(1.0, confidence));
	}
}
