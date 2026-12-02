package com.example.aismartcockpit.eval.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.JsonNode;

import java.util.List;

public record EvalTurnRequest(
		@NotBlank @Size(max = 500) String query,
		@Size(max = 64) String runId,
		@Size(max = 64) String sessionId,
		List<EvalFaultConfig> faults,
		JsonNode uiContext
) {
}
