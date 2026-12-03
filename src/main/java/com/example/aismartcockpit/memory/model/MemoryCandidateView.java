package com.example.aismartcockpit.memory.model;

import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record MemoryCandidateView(
		String id,
		String memoryKey,
		JsonNode value,
		String displayValue,
		MemorySource source,
		CandidateStatus status,
		BigDecimal confidence,
		String sourceSessionId,
		LocalDateTime createdAt
) {
}
