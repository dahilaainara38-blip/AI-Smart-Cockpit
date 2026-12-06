package com.example.aismartcockpit.assistant.audit;

import com.example.aismartcockpit.assistant.model.AgentAction;
import com.example.aismartcockpit.assistant.model.AgentIntent;
import com.example.aismartcockpit.assistant.model.AssistantTurnResponse;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ShadowAuditPolicyTests {

	private final ObjectMapper objectMapper = new ObjectMapper();

	@Test
	void skipsRuleFastCommandsWhenConfigured() {
		ShadowAuditPolicy policy = new ShadowAuditPolicy(true, 1.0, true);
		AssistantTurnResponse response = response(
				"RULE_FAST",
				AgentIntent.executeActions(List.of(action(
						"set_climate_temperature",
						"{\"temperature\":24}"
				)))
		);

		assertThat(policy.shouldAudit(response)).isFalse();
	}

	@Test
	void classifiesDoorAndWindowActionsAsHighRisk() {
		ShadowAuditPolicy policy = new ShadowAuditPolicy(true, 1.0, true);
		AssistantTurnResponse response = response(
				"DEEPSEEK_TOOL_CONFIRMATION",
				AgentIntent.proposeActions(List.of(action(
						"set_door_lock",
						"{\"locked\":false}"
				)))
		);

		assertThat(policy.classifyRisk(response)).isEqualTo("HIGH");
	}

	private AssistantTurnResponse response(
			String interpreter,
			AgentIntent intent
	) {
		return new AssistantTurnResponse(
				"SES-test",
				"test reply",
				"test reply",
				interpreter,
				intent,
				null,
				null,
				List.of(),
				List.of(),
				"IDLE"
		);
	}

	private AgentAction action(String tool, String parametersJson) {
		return new AgentAction(tool, objectMapper.readTree(parametersJson));
	}
}
