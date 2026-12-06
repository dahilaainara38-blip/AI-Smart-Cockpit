package com.example.aismartcockpit.assistant.audit;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class DeepSeekShadowCriticTests {

	private final DeepSeekShadowCritic critic = new DeepSeekShadowCritic(
			mock(ChatClient.Builder.class),
			new ObjectMapper()
	);

	@Test
	void parsesStructuredCriticVerdict() {
		ShadowCriticResult result = critic.parse("""
				{
				  "verdict":"POSSIBLE_MISMATCH",
				  "confidence":0.82,
				  "reason":"用户说打开车窗，但计划为关闭车窗",
				  "suggestedIntent":{"tool":"set_window_position"}
				}
				""");

		assertThat(result.verdict()).isEqualTo("POSSIBLE_MISMATCH");
		assertThat(result.confidence()).isEqualTo(0.82);
		assertThat(result.reason()).contains("打开车窗");
		assertThat(result.suggestedIntentJson()).contains("set_window_position");
	}

	@Test
	void rejectsUnknownVerdict() {
		assertThatThrownBy(() -> critic.parse("""
				{"verdict":"WRONG","confidence":1.0,"reason":"x"}
				"""))
				.isInstanceOf(IllegalArgumentException.class);
	}
}
