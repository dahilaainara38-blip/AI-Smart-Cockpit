package com.example.aismartcockpit.eval.model;

import java.util.List;

public record EvalRunResponse(
		String runId,
		List<EvalTurnResponse> turns
) {
}
