package com.example.aismartcockpit.assistant;

import com.example.aismartcockpit.assistant.model.AssistantTurnResponse;
import com.example.aismartcockpit.assistant.service.AssistantService;
import com.example.aismartcockpit.command.model.CommandStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class AssistantServiceTests {

	@Autowired
	private AssistantService assistantService;

	@Test
	void naturalLanguageTemperatureRequestCallsVehicleTool() {
		AssistantTurnResponse response = assistantService.handleTurn(
				"把空调调到24度",
				null,
				"assistant-test-24"
		);

		assertThat(response.interpreter()).isEqualTo("RULE_BASED");
		assertThat(response.toolName()).isEqualTo("set_climate_temperature");
		assertThat(response.command()).isNotNull();
		assertThat(response.command().status()).isEqualTo(CommandStatus.SUCCEEDED);
		assertThat(response.command().state().climate().temperature()).isEqualTo(24);
		assertThat(response.reply()).contains("24");
	}

	@Test
	void unsupportedTextDoesNotCallVehicleTool() {
		AssistantTurnResponse response = assistantService.handleTurn(
				"今天天气怎么样",
				null,
				null
		);

		assertThat(response.toolName()).isNull();
		assertThat(response.command()).isNull();
		assertThat(response.reply()).contains("空调温度");
	}
}
