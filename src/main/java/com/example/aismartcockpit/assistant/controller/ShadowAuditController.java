package com.example.aismartcockpit.assistant.controller;

import com.example.aismartcockpit.assistant.audit.ShadowAuditService;
import com.example.aismartcockpit.assistant.audit.ShadowAuditView;
import com.example.aismartcockpit.common.api.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping({"/api/assistant/audits", "/api/v1/assistant/audits"})
public class ShadowAuditController {

	private final ShadowAuditService shadowAuditService;

	public ShadowAuditController(ShadowAuditService shadowAuditService) {
		this.shadowAuditService = shadowAuditService;
	}

	@GetMapping
	public ApiResponse<List<ShadowAuditView>> recent() {
		return ApiResponse.ok(
				"recent shadow audits retrieved",
				shadowAuditService.recent()
		);
	}
}
