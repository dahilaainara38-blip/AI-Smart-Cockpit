package com.example.aismartcockpit.device.model;

public record AirCareState(
		String mode,
		int humidity,
		boolean ionizer
) {

	public static AirCareState initial() {
		return new AirCareState("AUTO", 45, false);
	}
}
