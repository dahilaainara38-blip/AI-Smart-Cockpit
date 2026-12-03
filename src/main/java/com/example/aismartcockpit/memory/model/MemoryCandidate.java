package com.example.aismartcockpit.memory.model;

public record MemoryCandidate(
		String memoryKey,
		String valueJson,
		MemorySource source,
		double confidence,
		boolean needsConfirmation
) {
}
