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
		var result = interpreter.interpret(new InterpretationContext(
				"我嗓子有点干",
				26,
				List.of(),
				null,
				null,
				MemoryContext.empty()
		));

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
}
