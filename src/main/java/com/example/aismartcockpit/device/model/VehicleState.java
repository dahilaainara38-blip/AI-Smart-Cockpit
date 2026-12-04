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
		AmbientLightState ambientLight,
		AudioState audio,
		AirCareState airCare
) {

	public VehicleState {
		windows = windows == null ? WindowState.initial() : windows;
		ambientLight = ambientLight == null
				? AmbientLightState.initial()
				: ambientLight;
		audio = audio == null ? AudioState.initial() : audio;
		airCare = airCare == null ? AirCareState.initial() : airCare;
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
				ambientLight,
				audio,
				airCare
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
				ambientLight,
				audio,
				airCare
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
				ambientLight,
				audio,
				airCare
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
				ambientLight,
				audio,
				airCare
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
				ambientLight,
				audio,
				airCare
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
				new AmbientLightState(power, color, brightness),
				audio,
				airCare
		);
	}

	public VehicleState withClimateMode(String mode) {
		return new VehicleState(
				vehicleId,
				online,
				powerState,
				parkingState,
				batteryLevel,
				new ClimateState(
						climate.power(),
						climate.temperature(),
						climate.fanLevel(),
						mode
				),
				seat,
				doors,
				windows,
				ambientLight,
				audio,
				airCare
		);
	}

	public VehicleState withVolume(int volume, boolean muted) {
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
				ambientLight,
				new AudioState(
						volume,
						muted,
						audio.playing(),
						audio.track(),
						audio.artist()
				),
				airCare
		);
	}

	public VehicleState withMediaPlayback(
			boolean playing,
			String track,
			String artist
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
				ambientLight,
				new AudioState(
						audio.volume(),
						audio.muted(),
						playing,
						track,
						artist
				),
				airCare
		);
	}

	public VehicleState withClimateFanLevel(int fanLevel) {
		return new VehicleState(
				vehicleId,
				online,
				powerState,
				parkingState,
				batteryLevel,
				new ClimateState(
						climate.power(),
						climate.temperature(),
						fanLevel,
						climate.mode()
				),
				seat,
				doors,
				windows,
				ambientLight,
				audio,
				airCare
		);
	}

	public VehicleState withAirCare(
			String mode,
			int humidity,
			boolean ionizer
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
				ambientLight,
				audio,
				new AirCareState(mode, humidity, ionizer)
		);
	}
}
