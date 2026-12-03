package com.example.aismartcockpit.memory.model;

public record MemoryExtractionResult(
		boolean created,
		boolean pending,
		String memoryKey,
		String reply
) {

	public static MemoryExtractionResult none() {
		return new MemoryExtractionResult(false, false, null, "");
	}
}
