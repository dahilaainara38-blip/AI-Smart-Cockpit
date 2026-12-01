package com.example.aismartcockpit.assistant.interpreter;

import com.example.aismartcockpit.assistant.model.AgentIntent;
import com.example.aismartcockpit.assistant.model.ConversationTurn;
import com.example.aismartcockpit.assistant.model.InterpretationContext;
import com.example.aismartcockpit.assistant.model.InterpretationResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

@Component
@Primary
@Conditional(DeepSeekConfiguredCondition.class)
public class DeepSeekIntentInterpreter implements IntentInterpreter {

	private static final Logger log = LoggerFactory.getLogger(
			DeepSeekIntentInterpreter.class
	);

	private static final String SYSTEM_PROMPT = """
			You classify smart-cockpit climate requests.
			Return JSON only. Do not use Markdown.

			Allowed output shapes:
			{"action":"SET_CLIMATE_TEMPERATURE","temperature":24,"delta":null}
			{"action":"SET_CLIMATE_TEMPERATURE","temperature":null,"delta":-1}
			{"action":"PROPOSE_CLIMATE_TEMPERATURE","temperature":23,"delta":null}
			{"action":"PROPOSE_CLIMATE_TEMPERATURE","temperature":null,"delta":-1}
			{"action":"UNSUPPORTED","temperature":null,"delta":null}

			SET means the user explicitly requested a temperature change.
			PROPOSE means the request is indirect and needs confirmation, such as feeling hot or cold.
			Use an absolute temperature when given, otherwise use delta.
			Do not answer the user and do not invent vehicle actions.
			""";

	private final ChatClient chatClient;
	private final RuleBasedIntentInterpreter fallback;
	private final DeepSeekIntentParser parser;

	public DeepSeekIntentInterpreter(
			ChatClient.Builder chatClientBuilder,
			RuleBasedIntentInterpreter fallback,
			DeepSeekIntentParser parser
	) {
		this.chatClient = chatClientBuilder
				.defaultSystem(SYSTEM_PROMPT)
				.build();
		this.fallback = fallback;
		this.parser = parser;
	}

	@Override
	public InterpretationResult interpret(InterpretationContext context) {
		try {
			String content = chatClient.prompt()
					.user(buildUserPrompt(context))
					.call()
					.content();
			AgentIntent intent = parser.parse(content);
			return new InterpretationResult(intent, "DEEPSEEK");
		}
		catch (RuntimeException exception) {
			log.warn(
					"DeepSeek intent interpretation failed; using rule fallback",
					exception
			);
			return fallback.interpret(context);
		}
	}

	private String buildUserPrompt(InterpretationContext context) {
		StringBuilder prompt = new StringBuilder();
		prompt.append("Current vehicle temperature: ")
				.append(context.currentTemperature())
				.append(" C\n");
		if (context.pendingTool() != null) {
			prompt.append("Pending action: ")
					.append(context.pendingTool())
					.append(" ")
					.append(context.pendingParameters())
					.append("\n");
		}
		prompt.append("Recent conversation:\n");
		for (ConversationTurn turn : context.recentMessages()) {
			prompt.append(turn.role())
					.append(": ")
					.append(turn.content())
					.append("\n");
		}
		prompt.append("Current user message: ")
				.append(context.message());
		return prompt.toString();
	}

}
