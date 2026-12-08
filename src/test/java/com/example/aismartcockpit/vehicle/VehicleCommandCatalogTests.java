package com.example.aismartcockpit.vehicle;

import com.example.aismartcockpit.command.model.CommandType;
import com.example.aismartcockpit.common.error.BusinessException;
import com.example.aismartcockpit.vehicle.spec.VehicleCommandCatalog;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class VehicleCommandCatalogTests {

	@Autowired
	private VehicleCommandCatalog commandCatalog;

	@Autowired
	private ObjectMapper objectMapper;

	@Test
	void registersEveryVehicleCommandExactlyOnce() {
		assertThat(commandCatalog.allSpecs())
				.hasSize(CommandType.values().length);
		assertThat(commandCatalog.buildConfirmationToolCallbacks())
				.hasSize(CommandType.values().length);
	}

	@Test
	void describesBrightnessOnlyAmbientLightWithoutClaimingItWasTurnedOff()
			throws Exception {
		String receipt = commandCatalog.describe(
				"set_ambient_light",
				objectMapper.readTree("{\"brightness\":65}"),
				true
		);

		assertThat(receipt).isEqualTo("已把氛围灯亮度设置为65%");
	}

	@Test
	void describesUnmuteAndCompletedTemperaturePerReceipts() throws Exception {
		assertThat(commandCatalog.describe(
				"set_volume",
				objectMapper.readTree("{\"muted\":false}"),
				true
		)).isEqualTo("已取消音量静音");

		assertThat(commandCatalog.describe(
				"set_climate_temperature",
				objectMapper.readTree("{\"temperature\":24}"),
				true
		)).isEqualTo("已把空调设置为24摄氏度");
	}

	@Test
	void doorLockConfirmationPolicyIsPartOfTheSpec() throws Exception {
		assertThat(commandCatalog.requiresConfirmation(
				"set_door_lock",
				objectMapper.readTree("{\"locked\":false}")
		)).isTrue();
	}

	@Test
	void strictJsonTypesAndFieldSpecificErrorCodesArePreserved() {
		assertThatThrownBy(() -> commandCatalog.parseAndValidate(
				commandCatalog.requireByType(CommandType.SET_WINDOW_POSITION),
				objectMapper.readTree(
						"{\"position\":\"ALL\",\"percent\":\"40\"}"
				)
		))
				.isInstanceOf(BusinessException.class)
				.satisfies(exception -> assertThat(
						((BusinessException) exception).getCode()
				).isEqualTo("INVALID_WINDOW_PERCENT"));

		assertThatThrownBy(() -> commandCatalog.parseAndValidate(
				commandCatalog.requireByType(CommandType.SET_AIR_CARE_MODE),
				objectMapper.readTree(
						"{\"mode\":\"HUMIDIFY\",\"humidity\":\"55\"}"
				)
		))
				.isInstanceOf(BusinessException.class)
				.satisfies(exception -> assertThat(
						((BusinessException) exception).getCode()
				).isEqualTo("INVALID_AIR_CARE_HUMIDITY"));
	}
}
