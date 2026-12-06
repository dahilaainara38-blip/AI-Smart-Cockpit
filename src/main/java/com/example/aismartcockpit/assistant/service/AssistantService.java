package com.example.aismartcockpit.assistant.service;

import com.example.aismartcockpit.assistant.agent.AgentRequestRouter;
import com.example.aismartcockpit.assistant.agent.ConversationAdvisor;
import com.example.aismartcockpit.assistant.agent.DynamicVehicleInspectionAgent;
import com.example.aismartcockpit.assistant.entity.AssistantMessageEntity;
import com.example.aismartcockpit.assistant.entity.AssistantSessionContextEntity;
import com.example.aismartcockpit.assistant.entity.AssistantSessionEntity;
import com.example.aismartcockpit.assistant.interpreter.ConfirmationInterpreter;
import com.example.aismartcockpit.assistant.interpreter.IntentInterpreter;
import com.example.aismartcockpit.assistant.interpreter.RuleBasedIntentInterpreter;
import com.example.aismartcockpit.assistant.model.AgentAction;
import com.example.aismartcockpit.assistant.model.AgentIntent;
import com.example.aismartcockpit.assistant.model.AgentIntentType;
import com.example.aismartcockpit.assistant.model.AssistantSessionResponse;
import com.example.aismartcockpit.assistant.model.AssistantTurnResponse;
import com.example.aismartcockpit.assistant.model.Confirmation;
import com.example.aismartcockpit.assistant.model.ConversationTurn;
import com.example.aismartcockpit.assistant.model.InterpretationContext;
import com.example.aismartcockpit.assistant.model.InterpretationResult;
import com.example.aismartcockpit.assistant.repository.AssistantMessageRepository;
import com.example.aismartcockpit.assistant.repository.AssistantSessionContextRepository;
import com.example.aismartcockpit.assistant.repository.AssistantSessionRepository;
import com.example.aismartcockpit.assistant.tool.VehicleToolRegistry;
import com.example.aismartcockpit.command.model.CommandExecutionResult;
import com.example.aismartcockpit.command.model.CommandStatus;
import com.example.aismartcockpit.common.error.BusinessException;
import com.example.aismartcockpit.domain.model.DomainCard;
import com.example.aismartcockpit.domain.model.DomainOutcome;
import com.example.aismartcockpit.domain.service.CrossDomainOrchestrator;
import com.example.aismartcockpit.memory.model.MemoryContext;
import com.example.aismartcockpit.memory.model.MemoryTurnOutcome;
import com.example.aismartcockpit.memory.service.MemoryContextBuilder;
import com.example.aismartcockpit.memory.service.MemoryTurnService;
import com.example.aismartcockpit.memory.service.SessionSummaryService;
import com.example.aismartcockpit.vehicle.service.VehicleControlService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.text.Normalizer;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class AssistantService {

	private static final Logger log = LoggerFactory.getLogger(AssistantService.class);

	private static final String DEMO_USER = "demo-user";
	private static final String VEHICLE_ID = "CAR-001";
	private static final String CLIMATE_TOOL = "set_climate_temperature";
	private static final String WORKFLOW_TOOL = "vehicle_workflow";
	private static final String VOLUME_TOOL = "set_volume";
	private static final String AIR_CARE_TOOL = "set_air_care_mode";
	private static final int MAX_ACTIONS = 5;
	private static final Duration PENDING_TTL = Duration.ofMinutes(2);
	private static final Pattern DRY_THROAT = Pattern.compile(
			".*(?:嗓子|喉咙).{0,4}干.*"
	);
	private static final Pattern STUFFY_CABIN = Pattern.compile(
			".*(?:有点闷|太闷|空气不流通).*"
	);

	private final IntentInterpreter intentInterpreter;
	private final RuleBasedIntentInterpreter fastIntentInterpreter;
	private final ConfirmationInterpreter confirmationInterpreter;
	private final CrossDomainOrchestrator crossDomainOrchestrator;
	private final MemoryTurnService memoryTurnService;
	private final MemoryContextBuilder memoryContextBuilder;
	private final SessionSummaryService sessionSummaryService;
	private final AgentRequestRouter requestRouter;
	private final ObjectProvider<ConversationAdvisor> conversationAdvisorProvider;
	private final ObjectProvider<DynamicVehicleInspectionAgent> dynamicAgentProvider;
	private final VehicleControlService vehicleControlService;
	private final VehicleToolRegistry toolRegistry;
	private final AssistantSessionRepository sessionRepository;
	private final AssistantSessionContextRepository contextRepository;
	private final AssistantMessageRepository messageRepository;
	private final ObjectMapper objectMapper;

	public AssistantService(
			IntentInterpreter intentInterpreter,
			RuleBasedIntentInterpreter fastIntentInterpreter,
			ConfirmationInterpreter confirmationInterpreter,
			CrossDomainOrchestrator crossDomainOrchestrator,
			MemoryTurnService memoryTurnService,
			MemoryContextBuilder memoryContextBuilder,
			SessionSummaryService sessionSummaryService,
			AgentRequestRouter requestRouter,
			ObjectProvider<ConversationAdvisor> conversationAdvisorProvider,
			ObjectProvider<DynamicVehicleInspectionAgent> dynamicAgentProvider,
			VehicleControlService vehicleControlService,
			VehicleToolRegistry toolRegistry,
			AssistantSessionRepository sessionRepository,
			AssistantSessionContextRepository contextRepository,
			AssistantMessageRepository messageRepository,
			ObjectMapper objectMapper
	) {
		this.intentInterpreter = intentInterpreter;
		this.fastIntentInterpreter = fastIntentInterpreter;
		this.confirmationInterpreter = confirmationInterpreter;
		this.crossDomainOrchestrator = crossDomainOrchestrator;
		this.memoryTurnService = memoryTurnService;
		this.memoryContextBuilder = memoryContextBuilder;
		this.sessionSummaryService = sessionSummaryService;
		this.requestRouter = requestRouter;
		this.conversationAdvisorProvider = conversationAdvisorProvider;
		this.dynamicAgentProvider = dynamicAgentProvider;
		this.vehicleControlService = vehicleControlService;
		this.toolRegistry = toolRegistry;
		this.sessionRepository = sessionRepository;
		this.contextRepository = contextRepository;
		this.messageRepository = messageRepository;
		this.objectMapper = objectMapper;
	}

	@Transactional
	public AssistantSessionResponse createSession() {
		AssistantSessionEntity session = sessionRepository.saveAndFlush(
				new AssistantSessionEntity(DEMO_USER, VEHICLE_ID)
		);
		contextRepository.saveAndFlush(
				new AssistantSessionContextEntity(session.getId())
		);
		return new AssistantSessionResponse(
				session.getId(),
				session.getVehicleId(),
				session.getSessionName(),
				session.getCreatedAt()
		);
	}

	@Transactional
	public AssistantTurnResponse handleTurn(
			String message,
			String sessionId,
			String idempotencyKey
	) {
		AssistantSessionEntity session = findOrCreateSession(sessionId);
		AssistantSessionContextEntity context = findContextForUpdate(session.getId());
		boolean pendingExpired = prepareContext(context);

		List<ConversationTurn> recentMessages = recentConversation(session.getId());
		AssistantMessageEntity userMessage = messageRepository.saveAndFlush(
				new AssistantMessageEntity(
				session.getId(),
				"USER",
				message,
				"TEXT",
				null,
				null
		));

		Confirmation confirmation = confirmationInterpreter.interpret(message);
		if (confirmation == Confirmation.YES) {
			return handleConfirmation(
					session,
					context,
					true,
					pendingExpired,
					idempotencyKey
			);
		}
		if (confirmation == Confirmation.NO) {
			return handleConfirmation(
					session,
					context,
					false,
					pendingExpired,
					idempotencyKey
			);
		}

		MemoryTurnOutcome memoryOutcome = memoryTurnService.handle(
				message,
				DEMO_USER,
				VEHICLE_ID,
				session.getId(),
				userMessage.getId()
		);
		if (memoryOutcome.handled()) {
			if (memoryOutcome.actions().isEmpty()) {
				return finishTurn(
						session,
						context,
						memoryOutcome.reply(),
						"MEMORY_SERVICE",
						AgentIntent.memoryOperation(),
						null,
						null,
						List.of()
				);
			}
			return executePlan(
					session,
					context,
					memoryOutcome.actions(),
					currentTemperature(),
					"MEMORY_SERVICE",
					AgentIntent.executeActions(memoryOutcome.actions()),
					idempotencyKey,
					memoryOutcome.reply(),
					memoryOutcome.reply(),
					List.of()
			);
		}

		int currentTemperature = currentTemperature();
		MemoryContext memoryContext = memoryContextBuilder.build(
				DEMO_USER,
				VEHICLE_ID,
				session.getId()
		);
		InterpretationContext interpretationContext = new InterpretationContext(
				message,
				currentTemperature,
				recentMessages,
				context.getPendingTool(),
				readPendingParameters(context.getPendingParametersJson()),
				memoryContext
		);
		if (!requestRouter.requiresDynamicInspection(message)
				&& requestRouter.prefersConversationalModel(message)) {
			ConversationAdvisor advisor = conversationAdvisorProvider.getIfAvailable();
			if (advisor != null) {
				try {
					String reply = advisor.answer(interpretationContext);
					return finishTurn(
							session,
							context,
							reply,
							"DEEPSEEK_CONVERSATION",
							AgentIntent.conversation(),
							null,
							null,
							List.of()
					);
				}
				catch (RuntimeException exception) {
					log.warn(
							"DeepSeek conversation failed; falling back to "
									+ "structured domain routing",
							exception
					);
				}
			}
		}
		DomainOutcome domainOutcome =
				crossDomainOrchestrator.route(interpretationContext);
		if (domainOutcome.handled()) {
			if (domainOutcome.actions().isEmpty()) {
				return finishTurn(
						session,
						context,
						domainOutcome.reply(),
						domainOutcome.spokenText(),
						"DOMAIN_WORKFLOW",
						AgentIntent.domainQuery(),
						null,
						null,
						List.of(),
						domainOutcome.cards()
				);
			}
			AgentIntent domainIntent =
					AgentIntent.executeActions(domainOutcome.actions());
			if (domainOutcome.requiresConfirmation()) {
				return proposePlan(
						session,
						context,
						domainOutcome.actions(),
						currentTemperature,
						"DOMAIN_WORKFLOW",
						domainIntent
				);
			}
			return executePlan(
					session,
					context,
					domainOutcome.actions(),
					currentTemperature,
					"DOMAIN_WORKFLOW",
					domainIntent,
					idempotencyKey,
					domainOutcome.reply(),
					domainOutcome.spokenText(),
					domainOutcome.cards()
			);
		}
		if (isDryThroatRequest(message)) {
			AgentIntent comfortIntent =
					AgentIntent.proposeActions(List.of(defaultHumidifyAction()));
			return proposePlan(
					session,
					context,
					comfortIntent.actions(),
					currentTemperature,
					"RULE_BASED",
					comfortIntent
			);
		}
		if (isStuffyCabinRequest(message)) {
			AgentIntent comfortIntent = AgentIntent.proposeActions(List.of(
					new AgentAction(
							"set_climate_mode",
							objectMapper.createObjectNode().put("mode", "FAN")
					)
			));
			return proposePlan(
					session,
					context,
					comfortIntent.actions(),
					currentTemperature,
					"RULE_BASED",
					comfortIntent
			);
		}
		InterpretationResult interpretation =
				fastVehicleInterpretation(message, interpretationContext);
		if (interpretation == null) {
			interpretation = interpret(
					message,
					interpretationContext,
					idempotencyKey
			);
		}
		AgentIntent intent = interpretation.intent();

		if (intent.type() == AgentIntentType.EXECUTE_VEHICLE_ACTIONS) {
			return executePlan(
					session,
					context,
					intent.actions(),
					currentTemperature,
					interpretation.source(),
					intent,
					idempotencyKey
			);
		}

		if (intent.type() == AgentIntentType.PROPOSE_VEHICLE_ACTIONS) {
			return proposePlan(
					session,
					context,
					intent.actions(),
					currentTemperature,
					interpretation.source(),
					intent
			);
		}

		if (intent.type() == AgentIntentType.SET_CLIMATE_TEMPERATURE) {
			int targetTemperature = resolveTemperature(intent, currentTemperature);
			return executePlan(
					session,
					context,
					List.of(climateTemperatureAction(targetTemperature)),
					currentTemperature,
					interpretation.source(),
					intent,
					idempotencyKey
			);
		}

		if (intent.type() == AgentIntentType.PROPOSE_CLIMATE_TEMPERATURE) {
			int targetTemperature = resolveTemperature(intent, currentTemperature);
			return proposePlan(
					session,
					context,
					List.of(climateTemperatureAction(targetTemperature)),
					currentTemperature,
					interpretation.source(),
					intent
			);
		}

		if (intent.type() == AgentIntentType.UNSUPPORTED) {
			ConversationAdvisor advisor = conversationAdvisorProvider.getIfAvailable();
			if (advisor != null) {
				try {
					String reply = advisor.answer(interpretationContext);
					return finishTurn(
							session,
							context,
							reply,
							"DEEPSEEK_CONVERSATION",
							AgentIntent.conversation(),
							null,
							null,
							List.of()
					);
				}
				catch (RuntimeException exception) {
					log.warn(
							"DeepSeek conversation fallback failed; "
									+ "returning generic capability reply",
							exception
					);
				}
			}
		}

		return finishTurn(
				session,
				context,
				"目前可以控制空调、座椅、车窗、氛围灯、门锁、音量和音乐，"
						+ "也可以查询天气和附近餐厅。",
				interpretation.source(),
				intent,
				null,
				null,
				List.of()
		);
	}

	private boolean isDryThroatRequest(String message) {
		String normalized = Normalizer.normalize(message, Normalizer.Form.NFKC)
				.replaceAll("\\s+", "");
		return DRY_THROAT.matcher(normalized).matches();
	}

	private boolean isStuffyCabinRequest(String message) {
		String normalized = Normalizer.normalize(message, Normalizer.Form.NFKC)
				.replaceAll("\\s+", "");
		return STUFFY_CABIN.matcher(normalized).matches();
	}

	private AgentAction defaultHumidifyAction() {
		return new AgentAction(
				AIR_CARE_TOOL,
				objectMapper.createObjectNode()
						.put("mode", "HUMIDIFY")
						.put("humidity", 55)
						.put("ionizer", false)
		);
	}

	private InterpretationResult interpret(
			String message,
			InterpretationContext interpretationContext,
			String idempotencyKey
	) {
		if (requestRouter.requiresDynamicInspection(message)) {
			DynamicVehicleInspectionAgent dynamicAgent =
					dynamicAgentProvider.getIfAvailable();
			if (dynamicAgent != null) {
				try {
					return dynamicAgent.interpret(
							interpretationContext,
							VEHICLE_ID,
							DEMO_USER,
							assistantIdempotencyKey(idempotencyKey)
					);
				}
				catch (RuntimeException exception) {
					log.warn(
							"Dynamic read-only vehicle inspection failed; "
									+ "falling back to structured interpreter",
							exception
					);
				}
			}
		}
		return intentInterpreter.interpret(interpretationContext);
	}

	private InterpretationResult fastVehicleInterpretation(
			String message,
			InterpretationContext context
	) {
		if (!looksLikeHighFrequencyVehicleCommand(message)) {
			return null;
		}
		InterpretationResult candidate = fastIntentInterpreter.interpret(context);
		if (candidate.intent().type() == AgentIntentType.UNSUPPORTED
				|| candidate.intent().actions().isEmpty()) {
			return null;
		}
		return new InterpretationResult(candidate.intent(), "RULE_FAST");
	}

	private boolean looksLikeHighFrequencyVehicleCommand(String message) {
		String normalized = Normalizer.normalize(message, Normalizer.Form.NFKC)
				.replaceAll("\\s+", "");
		return List.of(
				"空调",
				"温度",
				"再高",
				"再低",
				"风速",
				"风量",
				"座椅通风",
				"车窗",
				"氛围灯",
				"音量",
				"静音",
				"车门",
				"锁车",
				"解锁",
				"除湿",
				"制冷",
				"制热",
				"加湿",
				"净化"
		).stream().anyMatch(normalized::contains);
	}

	private AssistantTurnResponse executePlan(
			AssistantSessionEntity session,
			AssistantSessionContextEntity context,
			List<AgentAction> requestedActions,
			int currentTemperature,
			String source,
			AgentIntent intent,
			String idempotencyKey
	) {
		return executePlan(
				session,
				context,
				requestedActions,
				currentTemperature,
				source,
				intent,
				idempotencyKey,
				null,
				null,
				List.of()
		);
	}

	private AssistantTurnResponse executePlan(
			AssistantSessionEntity session,
			AssistantSessionContextEntity context,
			List<AgentAction> requestedActions,
			int currentTemperature,
			String source,
			AgentIntent intent,
			String idempotencyKey,
			String replyOverride,
			String spokenTextOverride,
			List<DomainCard> cards
	) {
		List<AgentAction> actions;
		try {
			actions = resolveAndValidateActions(requestedActions, currentTemperature);
		}
		catch (BusinessException exception) {
			return finishTurn(
					session,
					context,
					exception.getMessage(),
					exception.getMessage(),
					source,
					intent,
					null,
					null,
					List.of(),
					cards
			);
		}

		context.clearPending();
		List<CommandExecutionResult> commands = new ArrayList<>();
		for (int index = 0; index < actions.size(); index++) {
			AgentAction action = actions.get(index);
			CommandExecutionResult command = toolRegistry.execute(
					VEHICLE_ID,
					action,
					DEMO_USER,
					assistantIdempotencyKey(idempotencyKey) + "-" + index
			);
			commands.add(command);
		}

		CommandExecutionResult lastCommand = commands.get(commands.size() - 1);
		context.recordCommand(lastCommand.commandId());
		if (lastCommand.status() == CommandStatus.SUCCEEDED) {
			context.recordSuccessfulCommand(lastCommand.commandId());
		}
		contextRepository.saveAndFlush(context);
		String toolName = actions.size() == 1
				? actions.get(0).tool()
				: WORKFLOW_TOOL;
		String reply = replyOverride == null
				? buildPlanReply(actions, commands)
				: buildDomainPlanReply(replyOverride, commands);
		String spokenText = spokenTextOverride == null
				? reply
				: buildDomainPlanReply(spokenTextOverride, commands);

		return finishTurn(
				session,
				context,
				reply,
				spokenText,
				source,
				intent,
				toolName,
				lastCommand,
				commands,
				cards
		);
	}

	private AssistantTurnResponse proposePlan(
			AssistantSessionEntity session,
			AssistantSessionContextEntity context,
			List<AgentAction> requestedActions,
			int currentTemperature,
			String source,
			AgentIntent intent
	) {
		List<AgentAction> actions;
		try {
			actions = resolveAndValidateActions(requestedActions, currentTemperature);
		}
		catch (BusinessException exception) {
			return finishTurn(
					session,
					context,
					exception.getMessage(),
					source,
					intent,
					null,
					null,
					List.of()
			);
		}

		context.awaitConfirmation(
				WORKFLOW_TOOL,
				writePendingActions(actions),
				LocalDateTime.now().plus(PENDING_TTL)
		);
		contextRepository.saveAndFlush(context);
		return finishTurn(
				session,
				context,
				buildConfirmationQuestion(actions),
				source,
				intent,
				null,
				null,
				List.of()
		);
	}

	private AssistantTurnResponse handleConfirmation(
			AssistantSessionEntity session,
			AssistantSessionContextEntity context,
			boolean confirmed,
			boolean pendingExpired,
			String idempotencyKey
	) {
		if (!context.hasPendingAction()) {
			String reply = pendingExpired
					? "刚才的车辆操作已经过期，请重新告诉我。"
					: confirmed
							? "当前没有等待确认的车辆操作。"
							: "当前没有待取消的车辆操作。";
			return finishTurn(
					session,
					context,
					reply,
					"CONFIRMATION",
					AgentIntent.unsupported(),
					null,
					null,
					List.of()
			);
		}

		if (!confirmed) {
			context.clearPending();
			contextRepository.saveAndFlush(context);
			return finishTurn(
					session,
					context,
					"已取消待确认的车辆操作。",
					"CONFIRMATION",
					AgentIntent.unsupported(),
					null,
					null,
					List.of()
			);
		}

		List<AgentAction> actions = readPendingActions(context);
		if (actions.isEmpty()) {
			context.clearPending();
			contextRepository.saveAndFlush(context);
			return finishTurn(
					session,
					context,
					"待确认操作无效，已取消。",
					"CONFIRMATION",
					AgentIntent.unsupported(),
					null,
					null,
					List.of()
			);
		}

		return executePlan(
				session,
				context,
				actions,
				currentTemperature(),
				"CONFIRMATION",
				AgentIntent.executeActions(actions),
				idempotencyKey
		);
	}

	private List<AgentAction> resolveAndValidateActions(
			List<AgentAction> requestedActions,
			int currentTemperature
	) {
		if (requestedActions.isEmpty()) {
			throw new BusinessException(
					"EMPTY_ACTION_PLAN",
					"vehicle action plan is empty",
					HttpStatus.BAD_REQUEST
			);
		}
		if (requestedActions.size() > MAX_ACTIONS) {
			throw new BusinessException(
					"TOO_MANY_ACTIONS",
					"at most " + MAX_ACTIONS + " actions are allowed per turn",
					HttpStatus.BAD_REQUEST
			);
		}

		List<AgentAction> resolved = requestedActions.stream()
				.map(action -> resolveAction(action, currentTemperature))
				.toList();
		resolved.forEach(toolRegistry::validate);
		return resolved;
	}

	private AgentAction resolveAction(AgentAction action, int currentTemperature) {
		if (VOLUME_TOOL.equals(action.tool())) {
			JsonNode parameters = action.parameters();
			JsonNode delta = parameters.get("delta");
			if (delta == null || !delta.isIntegralNumber()) {
				return action;
			}
			int targetVolume = Math.max(
					0,
					Math.min(100, currentVolume() + delta.asInt())
			);
			return new AgentAction(
					VOLUME_TOOL,
					objectMapper.createObjectNode()
							.put("volume", targetVolume)
							.put("muted", false)
			);
		}
		if (!CLIMATE_TOOL.equals(action.tool())) {
			return action;
		}
		JsonNode parameters = action.parameters();
		JsonNode delta = parameters.get("delta");
		if (delta == null || !delta.isIntegralNumber()) {
			return action;
		}
		return climateTemperatureAction(currentTemperature + delta.asInt());
	}

	private AgentAction climateTemperatureAction(int temperature) {
		return new AgentAction(
				CLIMATE_TOOL,
				objectMapper.createObjectNode().put("temperature", temperature)
		);
	}

	private AssistantTurnResponse finishTurn(
			AssistantSessionEntity session,
			AssistantSessionContextEntity context,
			String reply,
			String source,
			AgentIntent intent,
			String toolName,
			CommandExecutionResult command,
			List<CommandExecutionResult> commands
	) {
		return finishTurn(
				session,
				context,
				reply,
				reply,
				source,
				intent,
				toolName,
				command,
				commands,
				List.of()
		);
	}

	private AssistantTurnResponse finishTurn(
			AssistantSessionEntity session,
			AssistantSessionContextEntity context,
			String reply,
			String spokenText,
			String source,
			AgentIntent intent,
			String toolName,
			CommandExecutionResult command,
			List<CommandExecutionResult> commands,
			List<DomainCard> cards
	) {
		messageRepository.saveAndFlush(new AssistantMessageEntity(
				session.getId(),
				"ASSISTANT",
				reply,
				"TEXT",
				toolName,
				command == null ? null : command.commandId()
		));
		if (cards != null && !cards.isEmpty()) {
			context.recordPresentedItems(
					cards.get(0).type(),
					writeActiveItems(cards),
					0
			);
			contextRepository.saveAndFlush(context);
		}
		sessionSummaryService.updateIfNeeded(session.getId());
		return new AssistantTurnResponse(
				session.getId(),
				reply,
				spokenText,
				source,
				intent,
				toolName,
				command,
				commands,
				cards,
				context.getState().name()
		);
	}

	private boolean prepareContext(AssistantSessionContextEntity context) {
		boolean pendingExpired = context.hasPendingAction()
				&& context.pendingExpired(LocalDateTime.now());
		if (pendingExpired) {
			context.clearPending();
			contextRepository.saveAndFlush(context);
		}
		return pendingExpired;
	}

	private AssistantSessionEntity findOrCreateSession(String sessionId) {
		if (sessionId == null || sessionId.isBlank()) {
			AssistantSessionEntity session = sessionRepository.saveAndFlush(
					new AssistantSessionEntity(DEMO_USER, VEHICLE_ID)
			);
			contextRepository.saveAndFlush(
					new AssistantSessionContextEntity(session.getId())
			);
			return session;
		}
		return sessionRepository.findById(sessionId)
				.orElseThrow(() -> new BusinessException(
						"SESSION_NOT_FOUND",
						"assistant session does not exist: " + sessionId,
						HttpStatus.NOT_FOUND
				));
	}

	private AssistantSessionContextEntity findContextForUpdate(String sessionId) {
		return contextRepository.findForUpdate(sessionId)
				.orElseGet(() -> contextRepository.saveAndFlush(
						new AssistantSessionContextEntity(sessionId)
				));
	}

	private List<ConversationTurn> recentConversation(String sessionId) {
		List<AssistantMessageEntity> messages = new ArrayList<>(
				messageRepository.findTop20BySessionIdOrderByCreatedAtDesc(sessionId)
		);
		Collections.reverse(messages);
		return messages.stream()
				.map(message -> new ConversationTurn(
						message.getMessageRole(),
						message.getContent()
				))
				.toList();
	}

	private String writeActiveItems(List<DomainCard> cards) {
		var items = objectMapper.createArrayNode();
		for (DomainCard card : cards) {
			for (var item : card.items()) {
				items.addObject()
						.put("label", item.label())
						.put("value", item.value());
			}
		}
		return objectMapper.writeValueAsString(items);
	}

	private List<AgentAction> readPendingActions(
			AssistantSessionContextEntity context
	) {
		JsonNode parameters = readPendingParameters(context.getPendingParametersJson());
		if (WORKFLOW_TOOL.equals(context.getPendingTool())
				&& parameters.isArray()) {
			List<AgentAction> actions = new ArrayList<>();
			for (int index = 0; index < parameters.size(); index++) {
				JsonNode node = parameters.get(index);
				actions.add(new AgentAction(
						node.path("tool").asString(""),
						node.get("parameters")
				));
			}
			return actions;
		}
		if (CLIMATE_TOOL.equals(context.getPendingTool())) {
			return List.of(new AgentAction(CLIMATE_TOOL, parameters));
		}
		return List.of();
	}

	private int currentTemperature() {
		return vehicleControlService.getStatus(VEHICLE_ID)
				.state()
				.climate()
				.temperature();
	}

	private int currentVolume() {
		return vehicleControlService.getStatus(VEHICLE_ID)
				.state()
				.audio()
				.volume();
	}

	private int resolveTemperature(AgentIntent intent, int currentTemperature) {
		if (intent.targetTemperature() != null) {
			return intent.targetTemperature();
		}
		return currentTemperature + intent.relativeDelta();
	}

	private JsonNode readPendingParameters(String parametersJson) {
		return parametersJson == null
				? objectMapper.createObjectNode()
				: objectMapper.readTree(parametersJson);
	}

	private String writePendingActions(List<AgentAction> actions) {
		return objectMapper.writeValueAsString(actions);
	}

	private String buildPlanReply(
			List<AgentAction> actions,
			List<CommandExecutionResult> commands
	) {
		long failed = commands.stream()
				.filter(command -> command.status() != CommandStatus.SUCCEEDED)
				.count();
		if (failed == 0 && actions.size() == 1) {
			return describeAction(actions.get(0), true);
		}
		if (failed == 0) {
			return "已完成" + commands.size() + "项车辆操作。";
		}
		return "已执行" + commands.size() + "项车辆操作，其中"
				+ failed + "项失败。";
	}

	private String buildDomainPlanReply(
			String baseReply,
			List<CommandExecutionResult> commands
	) {
		long failed = commands.stream()
				.filter(command -> command.status() != CommandStatus.SUCCEEDED)
				.count();
		if (failed == 0) {
			return baseReply;
		}
		return baseReply + " 有" + failed + "项车辆操作执行失败。";
	}

	private String buildConfirmationQuestion(List<AgentAction> actions) {
		if (actions.size() == 1) {
			return "要帮您" + describeAction(actions.get(0), false) + "吗？";
		}
		return "要帮您执行" + actions.size() + "项车辆操作吗？";
	}

	private String describeAction(AgentAction action, boolean completed) {
		JsonNode parameters = action.parameters();
		String prefix = completed ? "已" : "";
		return switch (action.tool()) {
			case CLIMATE_TOOL -> "把空调设置为"
					+ parameters.path("temperature").asInt() + "摄氏度";
			case "set_climate_power" -> prefix + "把空调"
					+ (parameters.path("power").asBoolean() ? "打开" : "关闭");
			case "set_seat_ventilation" -> prefix + "把座椅通风设置为"
					+ parameters.path("level").asInt() + "档";
			case "set_window_position" -> prefix + "把车窗开度设置为"
					+ parameters.path("percent").asInt() + "%";
			case "set_ambient_light" -> prefix + "把氛围灯"
					+ (parameters.path("power").asBoolean() ? "打开" : "关闭");
			case "set_door_lock" -> prefix + "把车门"
					+ (parameters.path("locked").asBoolean() ? "锁定" : "解锁");
			case "set_climate_mode" -> prefix + "把空调切换到"
					+ climateModeLabel(parameters.path("mode").asString());
			case "set_climate_fan_level" -> prefix + "把风速设置为"
					+ parameters.path("level").asInt() + "档";
			case "set_air_care_mode" -> prefix + "把空气护理设置为"
					+ airCareModeLabel(parameters.path("mode").asString());
			case "set_volume" -> prefix + "把音量设置为"
					+ parameters.path("volume").asInt() + "%";
			case "set_media_playback" -> prefix
					+ (parameters.path("playing").asBoolean()
							? "开始播放音乐"
							: "暂停音乐");
			default -> prefix + "完成车辆操作";
		};
	}

	private String climateModeLabel(String mode) {
		return switch (mode) {
			case "DRY" -> "除湿模式";
			case "COOL" -> "制冷模式";
			case "HEAT" -> "制热模式";
			case "FAN" -> "送风模式";
			default -> "自动模式";
		};
	}

	private String airCareModeLabel(String mode) {
		return switch (mode) {
			case "HUMIDIFY" -> "加湿模式";
			case "CLEAN" -> "净化模式";
			default -> "自动模式";
		};
	}

	private String assistantIdempotencyKey(String idempotencyKey) {
		if (idempotencyKey != null && !idempotencyKey.isBlank()) {
			return "assistant-" + idempotencyKey;
		}
		return "assistant-" + UUID.randomUUID();
	}
}
