package com.example.aismartcockpit.assistant.agent;

import com.example.aismartcockpit.assistant.interpreter.DeepSeekConfiguredCondition;
import com.example.aismartcockpit.assistant.model.ConversationTurn;
import com.example.aismartcockpit.assistant.model.InterpretationContext;
import com.example.aismartcockpit.eval.trace.TraceCapturingAdvisor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Conditional;
import org.springframework.stereotype.Component;

@Component
@Conditional(DeepSeekConfiguredCondition.class)
public class DeepSeekConversationAdvisor implements ConversationAdvisor {

	private static final String SAFETY_PROMPT = """
			Answer in concise, natural Chinese using the supplied conversation,
			vehicle state and presented-card context.
			You may recommend vehicle settings, but you cannot execute them and must
			not claim that anything has already been changed.
			If the user wants an actual vehicle change, ask them to issue an explicit
			command. Never invent weather, restaurant, music or vehicle facts.
			Supported vehicle functions are limited to climate power/temperature/mode,
			climate fan level, air care, seat ventilation level 0-3, windows, ambient
			light, door lock, volume and media playback.
			Never recommend seat position, massage, sunroof, autonomous driving or any
			function outside that list.
			Return plain text only, without Markdown or JSON, and keep it within
			about 120 Chinese characters.
			""";

	private final ChatClient chatClient;

	public DeepSeekConversationAdvisor(
			ChatClient.Builder chatClientBuilder,
			TraceCapturingAdvisor traceAdvisor,
			@Value("${assistant.persona.system-prompt}") String personaPrompt
	) {
		this.chatClient = chatClientBuilder
				.defaultSystem(personaPrompt.strip() + "\n\n" + SAFETY_PROMPT)
				.defaultAdvisors(traceAdvisor)
				.build();
	}

	@Override
	public String answer(InterpretationContext context) {
		String content = chatClient.prompt()
				.user(buildUserPrompt(context))
				.call()
				.content();
		if (content == null || content.isBlank()) {
			throw new IllegalStateException(
					"DeepSeek returned an empty conversational response"
			);
		}
		return content.strip();
	}

	private String buildUserPrompt(InterpretationContext context) {
		StringBuilder prompt = new StringBuilder();
		prompt.append("Current vehicle temperature: ")
				.append(context.currentTemperature())
				.append(" C\n");
		if (context.memory() != null) {
			if (!context.memory().sessionSummary().isBlank()) {
				prompt.append("Earlier conversation summary: ")
						.append(context.memory().sessionSummary())
						.append("\n");
			}
			if (!context.memory().preferences().isEmpty()) {
				prompt.append("Confirmed preferences: ")
						.append(context.memory().preferences())
						.append("\n");
			}
			if (!context.memory().recentOperations().isEmpty()) {
				prompt.append("Recent vehicle operations: ")
						.append(context.memory().recentOperations())
						.append("\n");
			}
			if (!context.memory().activeItems().isEmpty()) {
				prompt.append("Current presented-card items: ")
						.append(context.memory().activeItems())
						.append("\n");
			}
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
