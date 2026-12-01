package com.example.aismartcockpit.device.model;

public record VehicleState(
		String vehicleId,
		boolean online,
		String powerState,
		String parkingState,
		int batteryLevel,
		ClimateState climate,
		SeatState seat,
		DoorState doors,
		WindowState windows,
		AmbientLightState ambientLight
) {

	public VehicleState {
		windows = windows == null ? WindowState.initial() : windows;
		ambientLight = ambientLight == null
				? AmbientLightState.initial()
				: ambientLight;
	}

	public VehicleState withClimateTemperature(int temperature) {
		return new VehicleState(
				vehicleId,
				online,
				powerState,
				parkingState,
				batteryLevel,
				new ClimateState(
						climate.power(),
						temperature,
						climate.fanLevel(),
						climate.mode()
				),
				seat,
				doors,
				windows,
				ambientLight
		);
	}

	public VehicleState withClimatePower(boolean power) {
		return new VehicleState(
				vehicleId,
				online,
				powerState,
				parkingState,
				batteryLevel,
				new ClimateState(
						power,
						climate.temperature(),
						climate.fanLevel(),
						climate.mode()
				),
				seat,
				doors,
				windows,
				ambientLight
		);
	}

	public VehicleState withSeatVentilation(int level) {
		return new VehicleState(
				vehicleId,
				online,
				powerState,
				parkingState,
				batteryLevel,
				climate,
				new SeatState(level, seat.heating()),
				doors,
				windows,
				ambientLight
		);
	}

	public VehicleState withDoorLocked(boolean locked) {
		return new VehicleState(
				vehicleId,
				online,
				powerState,
				parkingState,
				batteryLevel,
				climate,
				seat,
				new DoorState(locked),
				windows,
				ambientLight
		);
	}

	public VehicleState withWindowPosition(String position, int percent) {
		return new VehicleState(
				vehicleId,
				online,
				powerState,
				parkingState,
				batteryLevel,
				climate,
				seat,
				doors,
				windows.withPosition(position, percent),
				ambientLight
		);
	}

	public VehicleState withAmbientLight(
			boolean power,
			String color,
			int brightness
	) {
		return new VehicleState(
				vehicleId,
				online,
				powerState,
				parkingState,
				batteryLevel,
				climate,
				seat,
				doors,
				windows,
				new AmbientLightState(power, color, brightness)
		);
	}
}
