package com.example.aismartcockpit.vehicle.model;

import com.example.aismartcockpit.device.model.VehicleState;

public record VehicleStatusResponse(
		long stateVersion,
		VehicleState state
) {
}
