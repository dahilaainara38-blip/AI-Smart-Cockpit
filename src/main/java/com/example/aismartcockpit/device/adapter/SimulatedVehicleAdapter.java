package com.example.aismartcockpit.device.adapter;

import com.example.aismartcockpit.device.entity.VehicleStateSnapshotEntity;
import com.example.aismartcockpit.device.model.DeviceCommand;
import com.example.aismartcockpit.device.model.DeviceResult;
import com.example.aismartcockpit.device.model.VehicleState;
import com.example.aismartcockpit.device.repository.VehicleStateSnapshotRepository;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
public class SimulatedVehicleAdapter implements VehicleDeviceAdapter {

	private final VehicleStateSnapshotRepository stateRepository;
	private final ObjectMapper objectMapper;

	public SimulatedVehicleAdapter(
			VehicleStateSnapshotRepository stateRepository,
			ObjectMapper objectMapper
	) {
		this.stateRepository = stateRepository;
		this.objectMapper = objectMapper;
	}

	@Override
	public DeviceResult getDeviceStatus(String vehicleId) {
		return stateRepository.findById(vehicleId)
				.map(this::toResult)
				.orElseGet(() -> DeviceResult.failure(
						"VEHICLE_NOT_FOUND",
						"vehicle does not exist: " + vehicleId
				));
	}

	@Override
	public DeviceResult executeCommand(String vehicleId, DeviceCommand command) {
		VehicleStateSnapshotEntity snapshot = stateRepository.findForUpdate(vehicleId)
				.orElseThrow(() -> new IllegalStateException(
						"vehicle state does not exist: " + vehicleId
				));
		VehicleState currentState = readState(snapshot.getStateJson());

		if (!currentState.online()) {
			return DeviceResult.failure("VEHICLE_OFFLINE", "vehicle is offline");
		}

		VehicleState updatedState = applyCommand(currentState, command);
		snapshot.updateState(writeState(updatedState));
		stateRepository.saveAndFlush(snapshot);

		return DeviceResult.success(updatedState, snapshot.getStateVersion());
	}

	private VehicleState applyCommand(VehicleState state, DeviceCommand command) {
		return switch (command.commandType()) {
			case "SET_CLIMATE_POWER" -> state.withClimatePower(
					command.parameters().path("power").asBoolean()
			);
			case "SET_CLIMATE_TEMPERATURE" -> state.withClimateTemperature(
					command.parameters().path("temperature").asInt()
			);
			case "SET_SEAT_VENTILATION" -> state.withSeatVentilation(
					command.parameters().path("level").asInt()
			);
			case "SET_WINDOW_POSITION" -> state.withWindowPosition(
					command.parameters().path("position").asString(),
					command.parameters().path("percent").asInt()
			);
			case "SET_AMBIENT_LIGHT" -> state.withAmbientLight(
					command.parameters().get("power") == null
							? state.ambientLight().power()
							: command.parameters().path("power").asBoolean(),
					command.parameters().get("color") == null
							? state.ambientLight().color()
							: command.parameters().path("color").asString(),
					command.parameters().get("brightness") == null
							? state.ambientLight().brightness()
							: command.parameters().path("brightness").asInt()
			);
			case "SET_DOOR_LOCK" -> state.withDoorLocked(
					command.parameters().path("locked").asBoolean()
			);
			case "SET_CLIMATE_MODE" -> state.withClimateMode(
					command.parameters().path("mode").asString()
			);
			case "SET_CLIMATE_FAN_LEVEL" -> state.withClimateFanLevel(
					command.parameters().path("level").asInt()
			);
			case "SET_AIR_CARE_MODE" -> state.withAirCare(
					command.parameters().path("mode").asString(),
					command.parameters().get("humidity") == null
							? state.airCare().humidity()
							: command.parameters().path("humidity").asInt(),
					command.parameters().get("ionizer") == null
							? state.airCare().ionizer()
							: command.parameters().path("ionizer").asBoolean()
			);
			case "SET_VOLUME" -> state.withVolume(
					command.parameters().get("volume") == null
							? state.audio().volume()
							: command.parameters().path("volume").asInt(),
					command.parameters().get("muted") == null
							? state.audio().muted()
							: command.parameters().path("muted").asBoolean()
			);
			case "SET_MEDIA_PLAYBACK" -> state.withMediaPlayback(
					command.parameters().path("playing").asBoolean(),
					command.parameters().get("track") == null
							? state.audio().track()
							: command.parameters().path("track").asString(),
					command.parameters().get("artist") == null
							? state.audio().artist()
							: command.parameters().path("artist").asString()
			);
			default -> throw new IllegalStateException(
					"unsupported command: " + command.commandType()
			);
		};
	}

	private DeviceResult toResult(VehicleStateSnapshotEntity snapshot) {
		return DeviceResult.success(
				readState(snapshot.getStateJson()),
				snapshot.getStateVersion()
		);
	}

	private VehicleState readState(String stateJson) {
		try {
			return objectMapper.readValue(stateJson, VehicleState.class);
		}
		catch (JacksonException exception) {
			throw new IllegalStateException("invalid vehicle state JSON", exception);
		}
	}

	private String writeState(VehicleState state) {
		try {
			return objectMapper.writeValueAsString(state);
		}
		catch (JacksonException exception) {
			throw new IllegalStateException("could not serialize vehicle state", exception);
		}
	}
}
