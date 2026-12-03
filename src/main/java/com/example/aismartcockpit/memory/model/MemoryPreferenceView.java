package com.example.aismartcockpit.memory.model;

import tools.jackson.databind.JsonNode;

public record MemoryPreferenceView(
		String memoryKey,
		JsonNode value,
		String displayValue
) {
}
