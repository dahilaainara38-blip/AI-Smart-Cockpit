package com.example.aismartcockpit.assistant.interpreter;

import com.example.aismartcockpit.assistant.model.AgentIntent;
import com.example.aismartcockpit.assistant.model.AgentIntentType;
import com.example.aismartcockpit.assistant.model.ConversationTurn;
import com.example.aismartcockpit.assistant.model.InterpretationContext;
import com.example.aismartcockpit.assistant.model.InterpretationResult;
import com.example.aismartcockpit.eval.trace.EvalTraceContext;
import com.example.aismartcockpit.eval.trace.TraceCapturingAdvisor;
import com.example.aismartcockpit.vehicle.spec.VehicleCommandCatalog;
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

	private static final String SYSTEM_PROMPT_TEMPLATE = """
			You classify smart-cockpit vehicle-control and cabin-audio requests.
			Return JSON only. Do not use Markdown.

			Allowed output shapes:
			{"action":"EXECUTE_VEHICLE_ACTIONS","actions":[{"tool":"set_climate_temperature","parameters":{"temperature":24}}]}
			{"action":"EXECUTE_VEHICLE_ACTIONS","actions":[{"tool":"set_climate_power","parameters":{"power":true}},{"tool":"set_seat_ventilation","parameters":{"level":1}}]}
			{"action":"PROPOSE_VEHICLE_ACTIONS","actions":[{"tool":"set_climate_temperature","parameters":{"delta":-1}}]}
			{"action":"UNSUPPORTED","actions":[]}

			Allowed tools:
			%s

			set_climate_temperature and set_volume also accept {"delta": integer}
			for relative adjustments.

			EXECUTE means the user explicitly requested the actions.
			PROPOSE means the request is indirect and needs confirmation.
			Always use PROPOSE for any door unlock request, even when explicit.
			Return at most 5 actions in execution order.
			Do not answer the user and do not invent vehicle actions.
			""";

	private final ChatClient chatClient;
	private final RuleBasedIntentInterpreter fallback;
	private final DeepSeekIntentParser parser;

	public DeepSeekIntentInterpreter(
			ChatClient.Builder chatClientBuilder,
			RuleBasedIntentInterpreter fallback,
			DeepSeekIntentParser parser,
			VehicleCommandCatalog commandCatalog,
			TraceCapturingAdvisor traceAdvisor
	) {
		this.chatClient = chatClientBuilder
				.defaultSystem(SYSTEM_PROMPT_TEMPLATE.formatted(
						commandCatalog.promptToolListing()
				))
				.defaultAdvisors(traceAdvisor)
				.build();
		this.fallback = fallback;
		this.parser = parser;
	}

	@Override
	public InterpretationResult interpret(InterpretationContext context) {
		try {
			if (EvalTraceContext.lastInjectedLlmFault() != null) {
				return fallback.interpret(context);
			}
			String userPrompt = buildUserPrompt(context);
			String injectedFault = TraceCapturingAdvisor.recordInjectedCall(
						SYSTEM_PROMPT_TEMPLATE.formatted("dynamically generated tool list"),
					userPrompt
			);
			if (injectedFault != null) {
				throw new TraceCapturingAdvisor.InjectedLlmException(
						injectedFault
				);
			}
			String content = chatClient.prompt()
					.user(userPrompt)
					.call()
					.content();
			AgentIntent intent = parser.parse(content);
			if (intent.type() == AgentIntentType.UNSUPPORTED) {
				InterpretationResult fallbackResult = fallback.interpret(context);
				if (fallbackResult.intent().type()
						!= AgentIntentType.UNSUPPORTED) {
					return fallbackResult;
				}
			}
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
		if (context.memory() != null) {
			if (!context.memory().sessionSummary().isBlank()) {
				prompt.append("Earlier conversation summary: ")
						.append(context.memory().sessionSummary())
						.append("\n");
			}
			if (!context.memory().preferences().isEmpty()) {
				prompt.append("Confirmed long-term preferences: ")
						.append(context.memory().preferences())
						.append("\n");
			}
			if (!context.memory().recentOperations().isEmpty()) {
				prompt.append("Recent executed operations: ")
						.append(context.memory().recentOperations())
						.append("\n");
			}
			if (!context.memory().activeItems().isEmpty()) {
				prompt.append("Current presented items: ")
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
