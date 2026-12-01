package com.example.aismartcockpit.device.model;

public record VehicleState(
		String vehicleId,
		boolean online,
		String powerState,
		String parkingState,
		int batteryLevel,
		ClimateState climate,
		SeatState seat,
		DoorState doors
) {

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
				doors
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
				doors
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
				doors
		);
	}
}
