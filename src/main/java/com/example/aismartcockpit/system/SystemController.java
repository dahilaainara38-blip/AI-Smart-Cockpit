package com.example.aismartcockpit.system;

import com.example.aismartcockpit.common.api.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class SystemController {

	@GetMapping("/health")
	public ApiResponse<HealthData> health() {
		return ApiResponse.ok(
				"service is healthy",
				new HealthData("AI-Smart-Cockpit", "UP")
		);
	}

	public record HealthData(String application, String status) {
	}
}
