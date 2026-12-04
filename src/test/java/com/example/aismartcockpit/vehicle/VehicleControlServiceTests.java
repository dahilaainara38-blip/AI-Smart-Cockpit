package com.example.aismartcockpit.vehicle;

import com.example.aismartcockpit.command.model.CommandExecutionResult;
import com.example.aismartcockpit.command.model.CommandStatus;
import com.example.aismartcockpit.command.model.CommandType;
import com.example.aismartcockpit.command.model.CreateVehicleCommandRequest;
import com.example.aismartcockpit.common.error.BusinessException;
import com.example.aismartcockpit.vehicle.service.VehicleControlService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.SqlConfig;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
@Sql(
		scripts = "/test-data-reset.sql",
		config = @SqlConfig(transactionMode = SqlConfig.TransactionMode.ISOLATED)
)
class VehicleControlServiceTests {

	@Autowired
	private VehicleControlService vehicleControlService;

	@Autowired
	private ObjectMapper objectMapper;

	@Test
	void car001StartsWithExpectedClimateState() {
		var status = vehicleControlService.getStatus("CAR-001");

		assertThat(status.stateVersion()).isEqualTo(1);
		assertThat(status.state().climate().temperature()).isEqualTo(26);
		assertThat(status.state().online()).isTrue();
	}

	@Test
	void settingTemperatureChangesActualDeviceStateAndIncrementsVersion() throws Exception {
		CreateVehicleCommandRequest request = new CreateVehicleCommandRequest(
				CommandType.SET_CLIMATE_TEMPERATURE,
				objectMapper.readTree("{\"temperature\":24}")
		);

		CommandExecutionResult result = vehicleControlService.executeCommand(
				"CAR-001",
				request,
				"test-user",
				"test-temperature-24"
		);

		assertThat(result.status()).isEqualTo(CommandStatus.SUCCEEDED);
		assertThat(result.commandId()).startsWith("CMD-");
		assertThat(result.stateVersion()).isEqualTo(2);
		assertThat(result.state().climate().temperature()).isEqualTo(24);
		assertThat(vehicleControlService.getStatus("CAR-001")
				.state().climate().temperature()).isEqualTo(24);
		assertThat(vehicleControlService.getCommand(result.commandId()).status())
				.isEqualTo(CommandStatus.SUCCEEDED);
	}

	@Test
	void idempotencyKeyReturnsTheOriginalCommand() throws Exception {
		CreateVehicleCommandRequest request = new CreateVehicleCommandRequest(
				CommandType.SET_CLIMATE_TEMPERATURE,
				objectMapper.readTree("{\"temperature\":24}")
		);

		CommandExecutionResult first = vehicleControlService.executeCommand(
				"CAR-001",
				request,
				"test-user",
				"same-request"
		);
		CommandExecutionResult second = vehicleControlService.executeCommand(
				"CAR-001",
				request,
				"test-user",
				"same-request"
		);

		assertThat(second.commandId()).isEqualTo(first.commandId());
		assertThat(second.stateVersion()).isEqualTo(first.stateVersion());
	}

	@Test
	void idempotencyKeyWithDifferentParametersReturnsConflict() throws Exception {
		CreateVehicleCommandRequest firstRequest = new CreateVehicleCommandRequest(
				CommandType.SET_CLIMATE_TEMPERATURE,
				objectMapper.readTree("{\"temperature\":24}")
		);
		CreateVehicleCommandRequest conflictingRequest = new CreateVehicleCommandRequest(
				CommandType.SET_CLIMATE_TEMPERATURE,
				objectMapper.readTree("{\"temperature\":30}")
		);

		CommandExecutionResult first = vehicleControlService.executeCommand(
				"CAR-001",
				firstRequest,
				"test-user",
				"conflicting-request"
		);

		assertThatThrownBy(() -> vehicleControlService.executeCommand(
				"CAR-001",
				conflictingRequest,
				"test-user",
				"conflicting-request"
		))
				.isInstanceOf(BusinessException.class)
				.satisfies(exception -> {
					BusinessException businessException =
							(BusinessException) exception;
					assertThat(businessException.getCode())
							.isEqualTo("IDEMPOTENCY_KEY_REUSED");
					assertThat(businessException.getStatus())
							.isEqualTo(HttpStatus.CONFLICT);
				});

		assertThat(vehicleControlService.getStatus("CAR-001")
				.state()
				.climate()
				.temperature()).isEqualTo(24);
		assertThat(vehicleControlService.getCommand(first.commandId())
				.stateVersion()).isEqualTo(first.stateVersion());
	}

	@Test
	void canonicalPayloadHashIgnoresObjectFieldOrder() throws Exception {
		CreateVehicleCommandRequest firstRequest = new CreateVehicleCommandRequest(
				CommandType.SET_AMBIENT_LIGHT,
				objectMapper.readTree(
						"{\"power\":true,\"color\":\"#4A90E2\",\"brightness\":50}"
				)
		);
		CreateVehicleCommandRequest sameSemanticRequest =
				new CreateVehicleCommandRequest(
						CommandType.SET_AMBIENT_LIGHT,
						objectMapper.readTree(
								"{\"brightness\":50,\"color\":\"#4A90E2\",\"power\":true}"
						)
				);

		CommandExecutionResult first = vehicleControlService.executeCommand(
				"CAR-001",
				firstRequest,
				"test-user",
				"ambient-canonical-key"
		);
		CommandExecutionResult second = vehicleControlService.executeCommand(
				"CAR-001",
				sameSemanticRequest,
				"test-user",
				"ambient-canonical-key"
		);

		assertThat(second.commandId()).isEqualTo(first.commandId());
		assertThat(second.stateVersion()).isEqualTo(first.stateVersion());
	}

	@Test
	void rejectsTemperatureOutsideSupportedRange() throws Exception {
		CreateVehicleCommandRequest request = new CreateVehicleCommandRequest(
				CommandType.SET_CLIMATE_TEMPERATURE,
				objectMapper.readTree("{\"temperature\":31}")
		);

		assertThatThrownBy(() -> vehicleControlService.executeCommand(
				"CAR-001",
				request,
				"test-user",
				null
		))
				.isInstanceOf(BusinessException.class)
				.hasMessageContaining("between 16 and 30");
	}

	@Test
	void supportsClimatePowerAndSeatVentilationCommands() throws Exception {
		CommandExecutionResult power = vehicleControlService.executeCommand(
				"CAR-001",
				new CreateVehicleCommandRequest(
						CommandType.SET_CLIMATE_POWER,
						objectMapper.readTree("{\"power\":false}")
				),
				"test-user",
				"power-command"
		);
		CommandExecutionResult seat = vehicleControlService.executeCommand(
				"CAR-001",
				new CreateVehicleCommandRequest(
						CommandType.SET_SEAT_VENTILATION,
						objectMapper.readTree("{\"level\":3}")
				),
				"test-user",
				"seat-command"
		);

		assertThat(power.status()).isEqualTo(CommandStatus.SUCCEEDED);
		assertThat(power.state().climate().power()).isFalse();
		assertThat(seat.state().seat().ventilation()).isEqualTo(3);
	}

	@Test
	void supportsWindowAmbientLightAndDoorCommands() throws Exception {
		CommandExecutionResult window = vehicleControlService.executeCommand(
				"CAR-001",
				new CreateVehicleCommandRequest(
						CommandType.SET_WINDOW_POSITION,
						objectMapper.readTree(
								"{\"position\":\"ALL\",\"percent\":50}"
						)
				),
				"test-user",
				"window-command"
		);
		CommandExecutionResult ambient = vehicleControlService.executeCommand(
				"CAR-001",
				new CreateVehicleCommandRequest(
						CommandType.SET_AMBIENT_LIGHT,
						objectMapper.readTree(
								"{\"power\":true,\"color\":\"#4A90E2\","
										+ "\"brightness\":70}"
						)
				),
				"test-user",
				"ambient-command"
		);
		CommandExecutionResult doors = vehicleControlService.executeCommand(
				"CAR-001",
				new CreateVehicleCommandRequest(
						CommandType.SET_DOOR_LOCK,
						objectMapper.readTree("{\"locked\":false}")
				),
				"test-user",
				"door-command"
		);

		assertThat(window.state().windows().positions().values())
				.containsOnly(50);
		assertThat(ambient.state().ambientLight().power()).isTrue();
		assertThat(ambient.state().ambientLight().color()).isEqualTo("#4A90E2");
		assertThat(ambient.state().ambientLight().brightness()).isEqualTo(70);
		assertThat(doors.state().doors().locked()).isFalse();
	}

	@Test
	void supportsVolumeClimateModeAndMockMediaCommands() throws Exception {
		CommandExecutionResult volume = vehicleControlService.executeCommand(
				"CAR-001",
				new CreateVehicleCommandRequest(
						CommandType.SET_VOLUME,
						objectMapper.readTree(
								"{\"volume\":42,\"muted\":false}"
						)
				),
				"test-user",
				"volume-command"
		);
		CommandExecutionResult mode = vehicleControlService.executeCommand(
				"CAR-001",
				new CreateVehicleCommandRequest(
						CommandType.SET_CLIMATE_MODE,
						objectMapper.readTree("{\"mode\":\"DRY\"}")
				),
				"test-user",
				"mode-command"
		);
		CommandExecutionResult media = vehicleControlService.executeCommand(
				"CAR-001",
				new CreateVehicleCommandRequest(
						CommandType.SET_MEDIA_PLAYBACK,
						objectMapper.readTree(
								"{\"playing\":true,\"track\":\"城市夜航\","
										+ "\"artist\":\"林间电台\"}"
						)
				),
				"test-user",
				"media-command"
		);

		assertThat(volume.state().audio().volume()).isEqualTo(42);
		assertThat(mode.state().climate().mode()).isEqualTo("DRY");
		assertThat(media.state().audio().playing()).isTrue();
		assertThat(media.state().audio().track()).isEqualTo("城市夜航");
	}

	@Test
	void supportsFanLevelAndAirCareCommands() throws Exception {
		CommandExecutionResult fan = vehicleControlService.executeCommand(
				"CAR-001",
				new CreateVehicleCommandRequest(
						CommandType.SET_CLIMATE_FAN_LEVEL,
						objectMapper.readTree("{\"level\":4}")
				),
				"test-user",
				"fan-level-command"
		);
		CommandExecutionResult airCare = vehicleControlService.executeCommand(
				"CAR-001",
				new CreateVehicleCommandRequest(
						CommandType.SET_AIR_CARE_MODE,
						objectMapper.readTree(
								"{\"mode\":\"HUMIDIFY\",\"humidity\":55}"
						)
				),
				"test-user",
				"air-care-command"
		);

		assertThat(fan.state().climate().fanLevel()).isEqualTo(4);
		assertThat(airCare.state().airCare().mode())
				.isEqualTo("HUMIDIFY");
		assertThat(airCare.state().airCare().humidity()).isEqualTo(55);
	}
}
