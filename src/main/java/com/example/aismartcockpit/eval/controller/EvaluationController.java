package com.example.aismartcockpit.eval.controller;

import com.example.aismartcockpit.common.api.ApiResponse;
import com.example.aismartcockpit.eval.model.EvalRunResponse;
import com.example.aismartcockpit.eval.model.EvalTurnRequest;
import com.example.aismartcockpit.eval.model.EvalTurnResponse;
import com.example.aismartcockpit.eval.service.EvaluationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping({"/api/eval", "/api/v1/eval"})
public class EvaluationController {

	private final EvaluationService evaluationService;

	public EvaluationController(EvaluationService evaluationService) {
		this.evaluationService = evaluationService;
	}

	@PostMapping("/turns")
	public EvalTurnResponse handleTurn(
			@Valid @RequestBody EvalTurnRequest request
	) {
		return evaluationService.handleTurn(request);
	}

	@GetMapping("/turns/{turnId}")
	public EvalTurnResponse getTurn(@PathVariable String turnId) {
		return evaluationService.getTurn(turnId);
	}

	@GetMapping("/runs/{runId}")
	public EvalRunResponse getRun(@PathVariable String runId) {
		return evaluationService.getRun(runId);
	}

	@PostMapping("/sessions/{sessionId}/reset")
	public ApiResponse<Void> resetSession(@PathVariable String sessionId) {
		evaluationService.resetSession(sessionId);
		return ApiResponse.ok("evaluation session reset", null);
	}
}
