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
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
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
}
