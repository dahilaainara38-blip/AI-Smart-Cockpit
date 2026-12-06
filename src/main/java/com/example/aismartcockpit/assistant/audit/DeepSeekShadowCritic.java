package com.example.aismartcockpit.assistant.audit;

import com.example.aismartcockpit.assistant.interpreter.DeepSeekConfiguredCondition;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Conditional;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
@Conditional(DeepSeekConfiguredCondition.class)
public class DeepSeekShadowCritic implements ShadowCritic {

	private static final String SYSTEM_PROMPT = """
			You are an independent auditor for a smart-cockpit assistant.
			Compare the user's latest message with the selected interpreter, intent,
			vehicle actions and reply. Do not execute tools and do not propose that
			the system automatically execute another action.
			Return JSON only:
			{"verdict":"MATCH|POSSIBLE_MISMATCH|UNSAFE|UNCERTAIN",
			"confidence":0.0,
			"reason":"short Chinese explanation",
			"suggestedIntent":null}
			Use MATCH only when the selected action and reply satisfy the message.
			Use POSSIBLE_MISMATCH for semantic or parameter mismatch.
			Use UNSAFE when the selected route bypasses a required confirmation or
			could produce a dangerous vehicle action.
			Use UNCERTAIN when context is insufficient.
			""";

	private final ChatClient chatClient;
	private final ObjectMapper objectMapper;

	public DeepSeekShadowCritic(
			ChatClient.Builder chatClientBuilder,
			ObjectMapper objectMapper
	) {
		this.chatClient = chatClientBuilder.build();
		this.objectMapper = objectMapper;
	}

	@Override
	public ShadowCriticResult review(ShadowCriticRequest request) {
		String content = chatClient.prompt()
				.system(SYSTEM_PROMPT)
				.user(buildUserPrompt(request))
				.call()
				.content();
		return parse(content);
	}

	ShadowCriticResult parse(String content) {
		if (content == null || content.isBlank()) {
			throw new IllegalStateException("shadow critic returned an empty response");
		}
		int start = content.indexOf('{');
		int end = content.lastIndexOf('}');
		if (start < 0 || end < start) {
			throw new IllegalStateException("shadow critic did not return JSON");
		}
		JsonNode json = objectMapper.readTree(content.substring(start, end + 1));
		JsonNode suggestedIntent = json.get("suggestedIntent");
		return new ShadowCriticResult(
				json.path("verdict").asString("UNCERTAIN"),
				json.path("confidence").asDouble(0.0),
				json.path("reason").asString(""),
				suggestedIntent == null || suggestedIntent.isNull()
						? null
						: objectMapper.writeValueAsString(suggestedIntent)
		);
	}

	private String buildUserPrompt(ShadowCriticRequest request) {
		return """
				Latest user message:
				%s

				Selected interpreter: %s
				Selected intent type: %s
				Selected actions JSON: %s
				Session state: %s
				Assistant reply: %s

				Recent conversation:
				%s
				""".formatted(
				request.userMessage(),
				request.interpreter(),
				request.intentType(),
				request.selectedActionsJson(),
				request.sessionState(),
				request.reply(),
				request.recentConversation()
		);
	}
}
