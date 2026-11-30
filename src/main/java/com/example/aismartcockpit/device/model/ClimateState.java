package com.example.aismartcockpit.device.model;

public record ClimateState(
		boolean power,
		int temperature,
		int fanLevel,
		String mode
) {
}
