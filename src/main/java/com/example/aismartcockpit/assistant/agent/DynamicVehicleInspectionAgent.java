package com.example.aismartcockpit.assistant.agent;

import com.example.aismartcockpit.assistant.interpreter.DeepSeekConfiguredCondition;
import com.example.aismartcockpit.assistant.interpreter.DeepSeekIntentParser;
import com.example.aismartcockpit.assistant.model.AgentAction;
import com.example.aismartcockpit.assistant.model.AgentIntent;
import com.example.aismartcockpit.assistant.model.InterpretationContext;
import com.example.aismartcockpit.assistant.model.InterpretationResult;
import com.example.aismartcockpit.eval.trace.TraceCapturingAdvisor;
import com.example.aismartcockpit.vehicle.spec.VehicleCommandCatalog;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.model.tool.ToolCallDecisions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Conditional;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
@Conditional(DeepSeekConfiguredCondition.class)
public class DynamicVehicleInspectionAgent {

	private static final String SYSTEM_PROMPT = """
			You are a smart-cockpit inspection and planning agent.
			Before proposing any changes, call at least one provided read-only vehicle tool.
			Never claim a vehicle change was executed: you can only inspect and propose.
			For a request to inspect and suggest comfort adjustments, always propose
			between 1 and 3 safe comfort actions based on the real vehicle state.
			Return unsupported only when the request is unrelated to vehicle comfort
			or no valid adjustment exists.

			For adjustments, call the provided write tools directly in the required order.
			All write tools pause for human confirmation and do not execute immediately.

			When no write tool is needed, return JSON only:
			{"action":"UNSUPPORTED","actions":[]}

			Return at most 5 actions. Door unlock must be included only as a proposal.
			Do not answer in natural language and do not use Markdown.
			""";

	private final ChatClient chatClient;
	private final VehicleReadTools readTools;
	private final List<ToolCallback> writeToolCallbacks;
	private final DeepSeekIntentParser parser;
	private final ObjectMapper objectMapper;

	public DynamicVehicleInspectionAgent(
			ChatClient.Builder chatClientBuilder,
			VehicleReadTools readTools,
			VehicleCommandCatalog commandCatalog,
			DeepSeekIntentParser parser,
			ObjectMapper objectMapper,
			TraceCapturingAdvisor traceAdvisor
	) {
		this.chatClient = chatClientBuilder
				.defaultSystem(SYSTEM_PROMPT)
				.defaultAdvisors(traceAdvisor)
				.build();
		this.readTools = readTools;
		this.writeToolCallbacks = commandCatalog.buildConfirmationToolCallbacks();
		this.parser = parser;
		this.objectMapper = objectMapper;
	}

	public InterpretationResult interpret(
			InterpretationContext context,
			String vehicleId,
			String requestedBy,
			String idempotencyKey
	) {
		ToolInvocationTrace trace = new ToolInvocationTrace();
		String prompt = buildUserPrompt(context);
		String injectedFault = TraceCapturingAdvisor.recordInjectedCall(
				SYSTEM_PROMPT,
				prompt
		);
		if (injectedFault != null) {
			throw new TraceCapturingAdvisor.InjectedLlmException(
					injectedFault
			);
		}
		ChatResponse response = chatClient.prompt()
				.user(prompt)
				.tools(readTools)
				.toolCallbacks(writeToolCallbacks)
				.toolContext(Map.of(
						"vehicleId", vehicleId,
						"requestedBy", requestedBy,
						"idempotencyKey", idempotencyKey,
						"toolInvocationTrace", trace
				))
				.call()
				.chatResponse();

		List<String> awaiting = ToolCallDecisions.awaitingDecision(response);
		if (!awaiting.isEmpty()) {
			List<AgentAction> actions = pausedActions(response.getResult().getOutput());
			return new InterpretationResult(
					AgentIntent.proposeActions(actions),
					"DEEPSEEK_TOOL_CONFIRMATION"
			);
		}

		String content = response.getResult().getOutput().getText();
		AgentIntent intent = parser.parse(content);
		return new InterpretationResult(
				intent,
				trace.hasToolCalls() ? "DEEPSEEK_TOOL_CALL" : "DEEPSEEK_DYNAMIC"
		);
	}

	private List<AgentAction> pausedActions(AssistantMessage message) {
		List<AgentAction> actions = new ArrayList<>();
		for (AssistantMessage.ToolCall toolCall : message.getToolCalls()) {
			actions.add(new AgentAction(
					toolCall.name(),
					objectMapper.readTree(toolCall.arguments())
			));
		}
		if (actions.isEmpty()) {
			throw new IllegalStateException(
					"Spring AI paused without any write tool calls"
			);
		}
		return actions;
	}

	private String buildUserPrompt(InterpretationContext context) {
		StringBuilder prompt = new StringBuilder(context.message());
		if (context.memory() != null) {
			if (!context.memory().sessionSummary().isBlank()) {
				prompt.append("\nEarlier conversation summary: ")
						.append(context.memory().sessionSummary());
			}
			if (!context.memory().preferences().isEmpty()) {
				prompt.append("\nConfirmed long-term preferences: ")
						.append(context.memory().preferences());
			}
			if (!context.memory().recentOperations().isEmpty()) {
				prompt.append("\nRecent executed operations: ")
						.append(context.memory().recentOperations());
			}
			if (!context.memory().activeItems().isEmpty()) {
				prompt.append("\nCurrent presented items: ")
						.append(context.memory().activeItems());
			}
		}
		return prompt.toString();
	}
}
