package com.example.aismartcockpit.memory.model;

import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record MemoryView(
		String id,
		String memoryKey,
		JsonNode value,
		String displayValue,
		MemorySource source,
		MemoryStatus status,
		BigDecimal confidence,
		String sourceSessionId,
		LocalDateTime createdAt,
		LocalDateTime updatedAt,
		LocalDateTime expiresAt
) {
}
