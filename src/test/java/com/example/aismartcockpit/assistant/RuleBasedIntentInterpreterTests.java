package com.example.aismartcockpit.assistant;

import com.example.aismartcockpit.assistant.interpreter.RuleBasedIntentInterpreter;
import com.example.aismartcockpit.assistant.model.AgentIntentType;
import com.example.aismartcockpit.assistant.model.InterpretationContext;
import com.example.aismartcockpit.memory.model.MemoryContext;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RuleBasedIntentInterpreterTests {

	private final RuleBasedIntentInterpreter interpreter =
			new RuleBasedIntentInterpreter(new ObjectMapper());

	@Test
	void dryThroatProducesAirCareProposal() {
		var result = interpret("我嗓子有点干");

		assertThat(result.intent().type())
				.isEqualTo(AgentIntentType.PROPOSE_VEHICLE_ACTIONS);
		assertThat(result.intent().actions()).singleElement()
				.satisfies(action -> {
					assertThat(action.tool())
							.isEqualTo("set_air_care_mode");
					assertThat(action.parameters().path("mode").asString())
							.isEqualTo("HUMIDIFY");
				});
	}

	@Test
	void uncomfortableCabinProposesFanMode() {
		var result = interpret("我有点闷");

		assertThat(result.intent().type())
				.isEqualTo(AgentIntentType.PROPOSE_VEHICLE_ACTIONS);
		assertThat(result.intent().actions()).singleElement()
				.satisfies(action -> {
					assertThat(action.tool()).isEqualTo("set_climate_mode");
					assertThat(action.parameters().path("mode").asString())
							.isEqualTo("FAN");
				});
	}

	@Test
	void singleWindowRequestKeepsItsPosition() {
		var result = interpret("只打开左前车窗");

		assertThat(result.intent().actions()).singleElement()
				.satisfies(action -> {
					assertThat(action.tool()).isEqualTo("set_window_position");
					assertThat(action.parameters().path("position").asString())
							.isEqualTo("FRONT_LEFT");
					assertThat(action.parameters().path("percent").asInt())
							.isEqualTo(100);
				});
	}

	@Test
	void namedAmbientColorProducesOneCombinedCommand() {
		var result = interpret("把氛围灯调成蓝色");

		assertThat(result.intent().actions()).singleElement()
				.satisfies(action -> {
					assertThat(action.tool()).isEqualTo("set_ambient_light");
					assertThat(action.parameters().path("power").asBoolean())
							.isTrue();
					assertThat(action.parameters().path("color").asString())
							.isEqualTo("#4A90E2");
				});
	}

	@Test
	void relativeTemperatureKeepsItsRequestedDelta() {
		var result = interpret("再高两度");

		assertThat(result.intent().actions()).singleElement()
				.satisfies(action -> {
					assertThat(action.tool())
							.isEqualTo("set_climate_temperature");
					assertThat(action.parameters().path("delta").asInt())
							.isEqualTo(2);
				});
	}

	@Test
	void relativeVolumeDoesNotAlsoChangeTemperature() {
		var result = interpret("音量调高一点");

		assertThat(result.intent().actions()).singleElement()
				.satisfies(action -> {
					assertThat(action.tool()).isEqualTo("set_volume");
					assertThat(action.parameters().path("delta").asInt())
							.isEqualTo(10);
				});
	}

	private com.example.aismartcockpit.assistant.model.InterpretationResult interpret(
			String message
	) {
		return interpreter.interpret(new InterpretationContext(
				message,
				26,
				List.of(),
				null,
				null,
				MemoryContext.empty()
		));
	}
}
