package com.example.aismartcockpit.device.model;

public record DeviceResult(
		boolean success,
		String code,
		String message,
		VehicleState state,
		long stateVersion
) {

	public static DeviceResult success(VehicleState state, long stateVersion) {
		return new DeviceResult(true, "OK", "device command executed", state, stateVersion);
	}

	public static DeviceResult failure(String code, String message) {
		return new DeviceResult(false, code, message, null, 0);
	}
}
