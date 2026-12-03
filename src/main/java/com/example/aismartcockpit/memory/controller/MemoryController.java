package com.example.aismartcockpit.memory.controller;

import com.example.aismartcockpit.common.api.ApiResponse;
import com.example.aismartcockpit.memory.model.MemoryCandidateView;
import com.example.aismartcockpit.memory.model.MemoryContext;
import com.example.aismartcockpit.memory.model.MemorySettingsView;
import com.example.aismartcockpit.memory.model.MemoryView;
import com.example.aismartcockpit.memory.service.MemoryContextBuilder;
import com.example.aismartcockpit.memory.service.MemoryService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

import java.util.List;

@RestController
@RequestMapping({"/api/memories", "/api/v1/memories"})
public class MemoryController {

	private static final String DEMO_USER = "demo-user";
	private static final String VEHICLE_ID = "CAR-001";

	private final MemoryService memoryService;
	private final MemoryContextBuilder contextBuilder;

	public MemoryController(
			MemoryService memoryService,
			MemoryContextBuilder contextBuilder
	) {
		this.memoryService = memoryService;
		this.contextBuilder = contextBuilder;
	}

	@GetMapping
	public ApiResponse<List<MemoryView>> listActive() {
		return ApiResponse.ok(
				"active memories",
				memoryService.listActive(DEMO_USER)
		);
	}

	@GetMapping("/pending")
	public ApiResponse<List<MemoryCandidateView>> listPending() {
		return ApiResponse.ok(
				"pending memory candidates",
				memoryService.listPending(DEMO_USER)
		);
	}

	@PostMapping("/candidates/{id}/confirm")
	public ApiResponse<MemoryView> confirmCandidate(@PathVariable String id) {
		return ApiResponse.ok(
				"memory candidate confirmed",
				memoryService.confirmCandidate(id, DEMO_USER)
		);
	}

	@PostMapping("/candidates/{id}/reject")
	public ApiResponse<Void> rejectCandidate(@PathVariable String id) {
		memoryService.rejectCandidate(id, DEMO_USER);
		return ApiResponse.ok("memory candidate rejected", null);
	}

	@PutMapping("/{id}")
	public ApiResponse<MemoryView> update(
			@PathVariable String id,
			@RequestBody JsonNode value
	) {
		return ApiResponse.ok(
				"memory updated",
				memoryService.update(id, DEMO_USER, value)
		);
	}

	@DeleteMapping("/{id}")
	public ApiResponse<Void> delete(@PathVariable String id) {
		memoryService.delete(id, DEMO_USER);
		return ApiResponse.ok("memory deleted", null);
	}

	@GetMapping("/settings")
	public ApiResponse<MemorySettingsView> settings() {
		return ApiResponse.ok(
				"memory settings",
				memoryService.settings(DEMO_USER)
		);
	}

	@GetMapping("/context/{sessionId}")
	public ApiResponse<MemoryContext> context(@PathVariable String sessionId) {
		return ApiResponse.ok(
				"memory context preview",
				contextBuilder.build(DEMO_USER, VEHICLE_ID, sessionId)
		);
	}

	@PutMapping("/settings")
	public ApiResponse<MemorySettingsView> updateSettings(
			@RequestBody MemorySettingsRequest request
	) {
		return ApiResponse.ok(
				"memory settings updated",
				memoryService.updateSettings(
						DEMO_USER,
						request.extractionEnabled(),
						request.retrievalEnabled()
				)
		);
	}

	public record MemorySettingsRequest(
			boolean extractionEnabled,
			boolean retrievalEnabled
	) {
	}
}
