package com.example.aismartcockpit.command.controller;

import com.example.aismartcockpit.command.model.CommandExecutionResult;
import com.example.aismartcockpit.common.api.ApiResponse;
import com.example.aismartcockpit.vehicle.service.VehicleControlService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/commands")
public class CommandController {

	private final VehicleControlService vehicleControlService;

	public CommandController(VehicleControlService vehicleControlService) {
		this.vehicleControlService = vehicleControlService;
	}

	@GetMapping("/{commandId}")
	public ApiResponse<CommandExecutionResult> getCommand(@PathVariable String commandId) {
		return ApiResponse.ok(
				"command retrieved",
				vehicleControlService.getCommand(commandId)
		);
	}
}
