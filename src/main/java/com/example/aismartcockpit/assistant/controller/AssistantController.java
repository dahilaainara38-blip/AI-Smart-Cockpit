package com.example.aismartcockpit.assistant.controller;

import com.example.aismartcockpit.assistant.audit.ShadowAuditService;
import com.example.aismartcockpit.assistant.model.AssistantSessionResponse;
import com.example.aismartcockpit.assistant.model.AssistantTurnRequest;
import com.example.aismartcockpit.assistant.model.AssistantTurnResponse;
import com.example.aismartcockpit.assistant.service.AssistantService;
import com.example.aismartcockpit.common.api.ApiResponse;
import com.example.aismartcockpit.common.context.CockpitRequestContext;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/assistant")
public class AssistantController {

	private final AssistantService assistantService;
	private final ShadowAuditService shadowAuditService;

	public AssistantController(
			AssistantService assistantService,
			ShadowAuditService shadowAuditService
	) {
		this.assistantService = assistantService;
		this.shadowAuditService = shadowAuditService;
	}

	@PostMapping("/sessions")
	public ApiResponse<AssistantSessionResponse> createSession(
			@RequestHeader(value = CockpitRequestContext.HEADER_USER_ID, required = false)
			String userId,
			@RequestHeader(value = CockpitRequestContext.HEADER_VEHICLE_ID, required = false)
			String vehicleId
	) {
		return ApiResponse.ok(
				"assistant session created",
				assistantService.createSession(
						CockpitRequestContext.of(userId, vehicleId)
				)
		);
	}

	@PostMapping("/turns")
	public ApiResponse<AssistantTurnResponse> handleTurn(
			@Valid @RequestBody AssistantTurnRequest request,
			@RequestHeader(value = "Idempotency-Key", required = false)
			String idempotencyKey,
			@RequestHeader(value = CockpitRequestContext.HEADER_USER_ID, required = false)
			String userId,
			@RequestHeader(value = CockpitRequestContext.HEADER_VEHICLE_ID, required = false)
			String vehicleId
	) {
		AssistantTurnResponse response = assistantService.handleTurn(
				request.message(),
				request.sessionId(),
				idempotencyKey,
				CockpitRequestContext.of(userId, vehicleId)
		);
		shadowAuditService.schedule(request.message(), response);
		return ApiResponse.ok(
				"assistant turn processed",
				response
		);
	}
}
