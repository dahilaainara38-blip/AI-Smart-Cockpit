package com.example.aismartcockpit.assistant.pipeline;

import com.example.aismartcockpit.assistant.agent.AgentRequestRouter;
import com.example.aismartcockpit.assistant.agent.ConversationAdvisor;
import com.example.aismartcockpit.assistant.model.AgentIntent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@Order(30)
public class ConversationalTurnHandler implements TurnHandler {

	private static final Logger log = LoggerFactory.getLogger(
			ConversationalTurnHandler.class
	);

	private final AgentRequestRouter requestRouter;
	private final ObjectProvider<ConversationAdvisor> advisorProvider;

	public ConversationalTurnHandler(
			AgentRequestRouter requestRouter,
			ObjectProvider<ConversationAdvisor> advisorProvider
	) {
		this.requestRouter = requestRouter;
		this.advisorProvider = advisorProvider;
	}

	@Override
	public Optional<TurnPlan> handle(TurnExecutionContext context) {
		String message = context.message();
		if (requestRouter.requiresDynamicInspection(message)
				|| !requestRouter.prefersConversationalModel(message)
				|| isConditionalDomainQuery(message)) {
			return Optional.empty();
		}
		ConversationAdvisor advisor = advisorProvider.getIfAvailable();
		if (advisor == null) {
			return Optional.empty();
		}
		try {
			return Optional.of(TurnPlan.reply(
					"DEEPSEEK_CONVERSATION",
					AgentIntent.conversation(),
					advisor.answer(context.toInterpretationContext())
			));
		}
		catch (RuntimeException exception) {
			log.warn(
					"DeepSeek conversation failed; falling back to downstream handlers",
					exception
			);
			return Optional.empty();
		}
	}

	private boolean isConditionalDomainQuery(String message) {
		return (message.contains("如果") || message.contains("要是"))
				&& (message.contains("天气") || message.contains("下雨"));
	}
}
