package com.example.aismartcockpit.vehicle.controller;

import com.example.aismartcockpit.command.model.CommandExecutionResult;
import com.example.aismartcockpit.command.model.CreateVehicleCommandRequest;
import com.example.aismartcockpit.common.api.ApiResponse;
import com.example.aismartcockpit.vehicle.model.VehicleStatusResponse;
import com.example.aismartcockpit.vehicle.service.VehicleControlService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/vehicles/{vehicleId}")
public class VehicleController {

	private static final String DEMO_USER = "demo-user";

	private final VehicleControlService vehicleControlService;

	public VehicleController(VehicleControlService vehicleControlService) {
		this.vehicleControlService = vehicleControlService;
	}

	@GetMapping("/status")
	public ApiResponse<VehicleStatusResponse> getStatus(@PathVariable String vehicleId) {
		return ApiResponse.ok(
				"vehicle status retrieved",
				vehicleControlService.getStatus(vehicleId)
		);
	}

	@PostMapping("/commands")
	public ApiResponse<CommandExecutionResult> executeCommand(
			@PathVariable String vehicleId,
			@Valid @RequestBody CreateVehicleCommandRequest request,
			@RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey
	) {
		return ApiResponse.ok(
				"vehicle command processed",
				vehicleControlService.executeCommand(
						vehicleId,
						request,
						DEMO_USER,
						idempotencyKey
				)
		);
	}
}
