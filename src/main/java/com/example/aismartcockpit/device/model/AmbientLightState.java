package com.example.aismartcockpit.device.model;

public record AmbientLightState(
		boolean power,
		String color,
		int brightness
) {

	public static AmbientLightState initial() {
		return new AmbientLightState(false, "#83C7C1", 40);
	}
}
