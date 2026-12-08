package com.example.aismartcockpit.assistant.service;

import com.example.aismartcockpit.assistant.model.AgentAction;
import com.example.aismartcockpit.assistant.model.AgentIntent;
import com.example.aismartcockpit.assistant.model.AssistantSessionResponse;
import com.example.aismartcockpit.assistant.model.AssistantTurnResponse;
import com.example.aismartcockpit.assistant.pipeline.TurnExecutionContext;
import com.example.aismartcockpit.assistant.pipeline.TurnHandler;
import com.example.aismartcockpit.assistant.pipeline.TurnPlan;
import com.example.aismartcockpit.assistant.tool.VehicleToolRegistry;
import com.example.aismartcockpit.command.model.CommandExecutionResult;
import com.example.aismartcockpit.command.model.CommandStatus;
import com.example.aismartcockpit.command.service.KeyedLockManager;
import com.example.aismartcockpit.common.context.CockpitRequestContext;
import com.example.aismartcockpit.common.error.BusinessException;
import com.example.aismartcockpit.memory.model.MemoryContext;
import com.example.aismartcockpit.memory.service.MemoryContextBuilder;
import com.example.aismartcockpit.vehicle.service.VehicleControlService;
import com.example.aismartcockpit.vehicle.spec.VehicleCommandCatalog;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class AssistantService {

	private static final String CLIMATE_TOOL = "set_climate_temperature";
	private static final String WORKFLOW_TOOL = "vehicle_workflow";
	private static final String VOLUME_TOOL = "set_volume";
	private static final int MAX_ACTIONS = 5;

	private final AssistantTurnPersistenceService persistenceService;
	private final List<TurnHandler> turnHandlers;
	private final MemoryContextBuilder memoryContextBuilder;
	private final VehicleControlService vehicleControlService;
	private final VehicleToolRegistry toolRegistry;
	private final VehicleCommandCatalog commandCatalog;
	private final KeyedLockManager lockManager;
	private final ObjectMapper objectMapper;

	public AssistantService(
			AssistantTurnPersistenceService persistenceService,
			List<TurnHandler> turnHandlers,
			MemoryContextBuilder memoryContextBuilder,
			VehicleControlService vehicleControlService,
			VehicleToolRegistry toolRegistry,
			VehicleCommandCatalog commandCatalog,
			KeyedLockManager lockManager,
			ObjectMapper objectMapper
	) {
		this.persistenceService = persistenceService;
		this.turnHandlers = turnHandlers;
		this.memoryContextBuilder = memoryContextBuilder;
		this.vehicleControlService = vehicleControlService;
		this.toolRegistry = toolRegistry;
		this.commandCatalog = commandCatalog;
		this.lockManager = lockManager;
		this.objectMapper = objectMapper;
	}

	public AssistantSessionResponse createSession() {
		return createSession(CockpitRequestContext.DEFAULT);
	}

	public AssistantSessionResponse createSession(
			CockpitRequestContext requestContext
	) {
		return persistenceService.createSession(requestContext);
	}

	public AssistantTurnResponse handleTurn(
			String message,
			String sessionId,
			String idempotencyKey
	) {
		return handleTurn(
				message,
				sessionId,
				idempotencyKey,
				CockpitRequestContext.DEFAULT
		);
	}

	/**
	 * Intentionally non-transactional. The short prepare and commit transactions
	 * surround all model, domain and REQUIRES_NEW vehicle execution work.
	 */
	public AssistantTurnResponse handleTurn(
			String message,
			String sessionId,
			String idempotencyKey,
			CockpitRequestContext requestContext
	) {
		CockpitRequestContext scope = requestContext == null
				? CockpitRequestContext.DEFAULT
				: requestContext;
		String resolvedSessionId = persistenceService.resolveSessionId(
				sessionId,
				scope
		);
		return lockManager.withLock(
				"assistant-session:" + resolvedSessionId,
				() -> processTurn(resolvedSessionId, message, idempotencyKey, scope)
		);
	}

	private AssistantTurnResponse processTurn(
			String sessionId,
			String message,
			String idempotencyKey,
			CockpitRequestContext scope
	) {
		var prepared = persistenceService.prepareTurn(sessionId, message);
		int currentTemperature = currentTemperature(scope.vehicleId());
		MemoryContext memoryContext = memoryContextBuilder.build(
				scope.userId(),
				scope.vehicleId(),
				sessionId
		);

		TurnExecutionContext context = new TurnExecutionContext(
				scope,
				sessionId,
				prepared.userMessageId(),
				message,
				idempotencyKey,
				prepared.pendingExpired(),
				prepared.hasPendingAction(),
				prepared.pendingTool(),
				prepared.pendingParameters(),
				prepared.recentMessages(),
				currentTemperature,
				memoryContext
		);

		return executeAndCommit(context, dispatch(context));
	}

	private TurnPlan dispatch(TurnExecutionContext context) {
		for (TurnHandler handler : turnHandlers) {
			Optional<TurnPlan> candidate = handler.handle(context);
			if (candidate.isPresent()) {
				return candidate.get();
			}
		}
		return TurnPlan.reply(
				"RULE_BASED",
				AgentIntent.unsupported(),
				"目前可以控制空调、座椅、车窗、氛围灯、门锁、音量和音乐，"
						+ "也可以查询天气和附近餐厅。"
		);
	}

	private AssistantTurnResponse executeAndCommit(
			TurnExecutionContext context,
			TurnPlan plan
	) {
		return switch (plan.kind()) {
			case REPLY_ONLY -> commitReply(context, plan, false);
			case CLEAR_PENDING_AND_REPLY -> commitReply(context, plan, true);
			case PROPOSE_ACTIONS -> commitProposal(context, plan);
			case EXECUTE_ACTIONS -> executeAndCommitPlan(context, plan);
		};
	}

	private AssistantTurnResponse commitReply(
			TurnExecutionContext context,
			TurnPlan plan,
			boolean clearPending
	) {
		String state = persistenceService.commitTurn(
				context.sessionId(),
				plan.reply(),
				null,
				null,
				plan.cards(),
				clearPending,
				null
		);
		return response(context, plan, plan.reply(), null, List.of(), state);
	}

	private AssistantTurnResponse commitProposal(
			TurnExecutionContext context,
			TurnPlan plan
	) {
		List<AgentAction> actions;
		try {
			actions = resolveAndValidateActions(
					plan.actions(),
					context.vehicleId(),
					context.currentTemperature()
			);
		}
		catch (BusinessException exception) {
			String state = persistenceService.commitTurn(
					context.sessionId(),
					exception.getMessage(),
					null,
					null,
					List.of(),
					false,
					null
			);
			return response(
					context,
					plan,
					exception.getMessage(),
					null,
					List.of(),
					state
			);
		}

		String question = buildConfirmationQuestion(actions);
		String state = persistenceService.commitTurn(
				context.sessionId(),
				question,
				null,
				null,
				List.of(),
				false,
				actions
		);
		return response(context, plan, question, null, List.of(), state);
	}

	private AssistantTurnResponse executeAndCommitPlan(
			TurnExecutionContext context,
			TurnPlan plan
	) {
		List<AgentAction> actions;
		try {
			actions = resolveAndValidateActions(
					plan.actions(),
					context.vehicleId(),
					context.currentTemperature()
			);
		}
		catch (BusinessException exception) {
			String state = persistenceService.commitTurn(
					context.sessionId(),
					exception.getMessage(),
					null,
					null,
					plan.cards(),
					false,
					null
			);
			return response(
					context,
					plan,
					exception.getMessage(),
					null,
					List.of(),
					state
			);
		}

		List<CommandExecutionResult> commands = new ArrayList<>();
		String baseKey = assistantIdempotencyKey(context.idempotencyKey());
		for (int index = 0; index < actions.size(); index++) {
			commands.add(toolRegistry.execute(
					context.vehicleId(),
					actions.get(index),
					context.userId(),
					baseKey + "-" + index
			));
		}

		CommandExecutionResult lastCommand = commands.getLast();
		String toolName = actions.size() == 1
				? actions.getFirst().tool()
				: WORKFLOW_TOOL;
		String reply = plan.reply() == null
				? buildPlanReply(actions, commands)
				: buildDomainPlanReply(plan.reply(), commands);
		String spokenText = plan.spokenText() == null
				? reply
				: buildDomainPlanReply(plan.spokenText(), commands);
		String state = persistenceService.commitTurn(
				context.sessionId(),
				reply,
				toolName,
				lastCommand,
				plan.cards(),
				true,
				null
		);
		return new AssistantTurnResponse(
				context.sessionId(),
				reply,
				spokenText,
				plan.source(),
				plan.intent(),
				toolName,
				lastCommand,
				commands,
				plan.cards(),
				state
		);
	}

	private AssistantTurnResponse response(
			TurnExecutionContext context,
			TurnPlan plan,
			String reply,
			CommandExecutionResult command,
			List<CommandExecutionResult> commands,
			String state
	) {
		return new AssistantTurnResponse(
				context.sessionId(),
				reply,
				plan.spokenText() == null ? reply : plan.spokenText(),
				plan.source(),
				plan.intent(),
				command == null ? null : plan.actions().getFirst().tool(),
				command,
				commands,
				plan.cards(),
				state
		);
	}

	private List<AgentAction> resolveAndValidateActions(
			List<AgentAction> requestedActions,
			String vehicleId,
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
				.map(action -> resolveAction(action, vehicleId, currentTemperature))
				.toList();
		resolved.forEach(toolRegistry::validate);
		return resolved;
	}

	private AgentAction resolveAction(
			AgentAction action,
			String vehicleId,
			int currentTemperature
	) {
		if (VOLUME_TOOL.equals(action.tool())) {
			JsonNode delta = action.parameters().get("delta");
			if (delta == null || !delta.isIntegralNumber()) {
				return action;
			}
			int targetVolume = Math.max(
					0,
					Math.min(100, currentVolume(vehicleId) + delta.asInt())
			);
			return new AgentAction(
					VOLUME_TOOL,
					objectMapper.createObjectNode()
							.put("volume", targetVolume)
							.put("muted", false)
			);
		}
		if (CLIMATE_TOOL.equals(action.tool())) {
			JsonNode delta = action.parameters().get("delta");
			if (delta == null || !delta.isIntegralNumber()) {
				return action;
			}
			return new AgentAction(
					CLIMATE_TOOL,
					objectMapper.createObjectNode()
							.put("temperature", currentTemperature + delta.asInt())
			);
		}
		return action;
	}

	private int currentTemperature(String vehicleId) {
		return vehicleControlService.getStatus(vehicleId)
				.state()
				.climate()
				.temperature();
	}

	private int currentVolume(String vehicleId) {
		return vehicleControlService.getStatus(vehicleId)
				.state()
				.audio()
				.volume();
	}

	private String buildPlanReply(
			List<AgentAction> actions,
			List<CommandExecutionResult> commands
	) {
		long failed = commands.stream()
				.filter(command -> command.status() != CommandStatus.SUCCEEDED)
				.count();
		if (failed == 0 && actions.size() == 1) {
			return commandCatalog.describe(
					actions.getFirst().tool(),
					actions.getFirst().parameters(),
					true
			);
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
		return failed == 0
				? baseReply
				: baseReply + " 有" + failed + "项车辆操作执行失败。";
	}

	private String buildConfirmationQuestion(List<AgentAction> actions) {
		if (actions.size() == 1) {
			return "要帮您" + commandCatalog.describe(
					actions.getFirst().tool(),
					actions.getFirst().parameters(),
					false
			) + "吗？";
		}
		return "要帮您执行" + actions.size() + "项车辆操作吗？";
	}

	private String assistantIdempotencyKey(String idempotencyKey) {
		if (idempotencyKey != null && !idempotencyKey.isBlank()) {
			return "assistant-" + idempotencyKey;
		}
		return "assistant-" + UUID.randomUUID();
	}
}
