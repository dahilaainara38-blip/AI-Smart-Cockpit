package com.example.aismartcockpit.assistant.pipeline;

import com.example.aismartcockpit.assistant.agent.AgentRequestRouter;
import com.example.aismartcockpit.assistant.agent.ConversationAdvisor;
import com.example.aismartcockpit.assistant.agent.DynamicVehicleInspectionAgent;
import com.example.aismartcockpit.assistant.interpreter.IntentInterpreter;
import com.example.aismartcockpit.assistant.model.AgentAction;
import com.example.aismartcockpit.assistant.model.AgentIntent;
import com.example.aismartcockpit.assistant.model.AgentIntentType;
import com.example.aismartcockpit.assistant.model.InterpretationContext;
import com.example.aismartcockpit.assistant.model.InterpretationResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@Order(60)
public class AgentFallbackTurnHandler implements TurnHandler {

	private static final Logger log = LoggerFactory.getLogger(
			AgentFallbackTurnHandler.class
	);
	private static final String CLIMATE_TOOL = "set_climate_temperature";

	private final AgentRequestRouter requestRouter;
	private final ObjectProvider<DynamicVehicleInspectionAgent> agentProvider;
	private final ObjectProvider<ConversationAdvisor> conversationAdvisorProvider;
	private final IntentInterpreter intentInterpreter;
	private final ObjectMapper objectMapper;

	public AgentFallbackTurnHandler(
			AgentRequestRouter requestRouter,
			ObjectProvider<DynamicVehicleInspectionAgent> agentProvider,
			ObjectProvider<ConversationAdvisor> conversationAdvisorProvider,
			IntentInterpreter intentInterpreter,
			ObjectMapper objectMapper
	) {
		this.requestRouter = requestRouter;
		this.agentProvider = agentProvider;
		this.conversationAdvisorProvider = conversationAdvisorProvider;
		this.intentInterpreter = intentInterpreter;
		this.objectMapper = objectMapper;
	}

	@Override
	public Optional<TurnPlan> handle(TurnExecutionContext context) {
		InterpretationResult interpretation = interpret(context);
		AgentIntent intent = interpretation.intent();
		String source = interpretation.source();
		if (intent.type() == AgentIntentType.UNSUPPORTED) {
			ConversationAdvisor advisor = conversationAdvisorProvider.getIfAvailable();
			if (advisor != null) {
				try {
					return Optional.of(TurnPlan.reply(
							"DEEPSEEK_CONVERSATION",
							AgentIntent.conversation(),
							advisor.answer(context.toInterpretationContext())
					));
				}
				catch (RuntimeException exception) {
					log.warn(
							"Conversation fallback failed; returning capability reply",
							exception
					);
				}
			}
		}

		return Optional.of(switch (intent.type()) {
			case EXECUTE_VEHICLE_ACTIONS -> TurnPlan.execute(
					source,
					intent,
					intent.actions(),
					null,
					null,
					List.of()
			);
			case PROPOSE_VEHICLE_ACTIONS -> TurnPlan.propose(
					source,
					intent,
					intent.actions()
			);
			case SET_CLIMATE_TEMPERATURE -> TurnPlan.execute(
					source,
					intent,
					List.of(climateAction(
							resolveTemperature(intent, context.currentTemperature())
					)),
					null,
					null,
					List.of()
			);
			case PROPOSE_CLIMATE_TEMPERATURE -> TurnPlan.propose(
					source,
					intent,
					List.of(climateAction(
							resolveTemperature(intent, context.currentTemperature())
					))
			);
			default -> TurnPlan.reply(
					source,
					intent,
					"目前可以控制空调、座椅、车窗、氛围灯、门锁、音量和音乐，"
							+ "也可以查询天气和附近餐厅。"
			);
		});
	}

	private InterpretationResult interpret(TurnExecutionContext context) {
		InterpretationContext interpretationContext =
				context.toInterpretationContext();
		if (requestRouter.requiresDynamicInspection(context.message())) {
			DynamicVehicleInspectionAgent agent = agentProvider.getIfAvailable();
			if (agent != null) {
				try {
					String key = context.idempotencyKey() == null
							|| context.idempotencyKey().isBlank()
							? "assistant-" + UUID.randomUUID()
							: "assistant-" + context.idempotencyKey();
					return agent.interpret(
							interpretationContext,
							context.vehicleId(),
							context.userId(),
							key
					);
				}
				catch (RuntimeException exception) {
					log.warn(
							"Dynamic vehicle inspection failed; using structured fallback",
							exception
					);
				}
			}
		}
		return intentInterpreter.interpret(interpretationContext);
	}

	private int resolveTemperature(AgentIntent intent, int currentTemperature) {
		if (intent.targetTemperature() != null) {
			return intent.targetTemperature();
		}
		return currentTemperature + intent.relativeDelta();
	}

	private AgentAction climateAction(int temperature) {
		return new AgentAction(
				CLIMATE_TOOL,
				objectMapper.createObjectNode().put("temperature", temperature)
		);
	}
}
