package com.example.aismartcockpit.assistant.interpreter;

import com.example.aismartcockpit.assistant.model.AgentIntent;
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
			{"action":"UNSUPPORTED","temperature":null,"delta":null}

			Use an absolute temperature for requests like "set climate to 24 degrees".
			Use delta for relative requests such as "lower it a little" or "one degree warmer".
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
	public InterpretationResult interpret(String message) {
		try {
			String content = chatClient.prompt()
					.user(message)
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
			return fallback.interpret(message);
		}
	}

}
