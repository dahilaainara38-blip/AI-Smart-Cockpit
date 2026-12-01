package com.example.aismartcockpit.assistant.service;

import com.example.aismartcockpit.assistant.entity.AssistantMessageEntity;
import com.example.aismartcockpit.assistant.entity.AssistantSessionContextEntity;
import com.example.aismartcockpit.assistant.entity.AssistantSessionEntity;
import com.example.aismartcockpit.assistant.interpreter.ConfirmationInterpreter;
import com.example.aismartcockpit.assistant.interpreter.IntentInterpreter;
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
import com.example.aismartcockpit.command.model.CommandExecutionResult;
import com.example.aismartcockpit.command.model.CommandStatus;
import com.example.aismartcockpit.command.model.CommandType;
import com.example.aismartcockpit.command.model.CreateVehicleCommandRequest;
import com.example.aismartcockpit.common.error.BusinessException;
import com.example.aismartcockpit.vehicle.service.VehicleControlService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Service
public class AssistantService {

	private static final String DEMO_USER = "demo-user";
	private static final String VEHICLE_ID = "CAR-001";
	private static final String CLIMATE_TOOL = "set_climate_temperature";
	private static final Duration PENDING_TTL = Duration.ofMinutes(2);

	private final IntentInterpreter intentInterpreter;
	private final ConfirmationInterpreter confirmationInterpreter;
	private final VehicleControlService vehicleControlService;
	private final AssistantSessionRepository sessionRepository;
	private final AssistantSessionContextRepository contextRepository;
	private final AssistantMessageRepository messageRepository;
	private final ObjectMapper objectMapper;

	public AssistantService(
			IntentInterpreter intentInterpreter,
			ConfirmationInterpreter confirmationInterpreter,
			VehicleControlService vehicleControlService,
			AssistantSessionRepository sessionRepository,
			AssistantSessionContextRepository contextRepository,
			AssistantMessageRepository messageRepository,
			ObjectMapper objectMapper
	) {
		this.intentInterpreter = intentInterpreter;
		this.confirmationInterpreter = confirmationInterpreter;
		this.vehicleControlService = vehicleControlService;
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
		LocalDateTime now = LocalDateTime.now();
		boolean pendingExpired = context.hasPendingAction()
				&& context.pendingExpired(now);
		if (pendingExpired) {
			context.clearPending();
			contextRepository.saveAndFlush(context);
		}

		List<ConversationTurn> recentMessages = recentConversation(session.getId());
		messageRepository.saveAndFlush(new AssistantMessageEntity(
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

		int currentTemperature = currentTemperature();
		InterpretationContext interpretationContext = new InterpretationContext(
				message,
				currentTemperature,
				recentMessages,
				context.getPendingTool(),
				readPendingParameters(context.getPendingParametersJson())
		);
		InterpretationResult interpretation = intentInterpreter.interpret(
				interpretationContext
		);
		AgentIntent intent = interpretation.intent();

		if (intent.type() == AgentIntentType.SET_CLIMATE_TEMPERATURE) {
			int targetTemperature = resolveTemperature(intent, currentTemperature);
			if (!validTemperature(targetTemperature)) {
				return finishTurn(
						session,
						context,
						temperatureRangeReply(),
						interpretation.source(),
						intent,
						null,
						null
				);
			}
			context.clearPending();
			CommandExecutionResult command = executeClimateCommand(
					targetTemperature,
					idempotencyKey
			);
			context.recordCommand(command.commandId());
			contextRepository.saveAndFlush(context);
			return finishTurn(
					session,
					context,
					buildReply(command, targetTemperature),
					interpretation.source(),
					intent,
					CLIMATE_TOOL,
					command
			);
		}

		if (intent.type() == AgentIntentType.PROPOSE_CLIMATE_TEMPERATURE) {
			int targetTemperature = resolveTemperature(intent, currentTemperature);
			if (!validTemperature(targetTemperature)) {
				return finishTurn(
						session,
						context,
						temperatureRangeReply(),
						interpretation.source(),
						intent,
						null,
						null
				);
			}
			context.awaitConfirmation(
					CLIMATE_TOOL,
					writePendingParameters(targetTemperature),
					LocalDateTime.now().plus(PENDING_TTL)
			);
			contextRepository.saveAndFlush(context);
			return finishTurn(
					session,
					context,
					"要帮您把空调设置为" + targetTemperature + "摄氏度吗？",
					interpretation.source(),
					intent,
					null,
					null
			);
		}

		return finishTurn(
				session,
				context,
				"目前可以控制空调温度，例如“把空调调到24度”。",
				interpretation.source(),
				intent,
				null,
				null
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
					? "刚才的空调操作已经过期，请重新告诉我。"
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
					null
			);
		}

		if (!confirmed) {
			context.clearPending();
			contextRepository.saveAndFlush(context);
			return finishTurn(
					session,
					context,
					"已取消待确认的空调操作。",
					"CONFIRMATION",
					AgentIntent.unsupported(),
					null,
					null
			);
		}

		if (!CLIMATE_TOOL.equals(context.getPendingTool())) {
			context.clearPending();
			contextRepository.saveAndFlush(context);
			return finishTurn(
					session,
					context,
					"待确认操作不受支持，已取消。",
					"CONFIRMATION",
					AgentIntent.unsupported(),
					null,
					null
			);
		}

		int targetTemperature = readPendingParameters(
				context.getPendingParametersJson()
		).path("temperature").asInt();
		AgentIntent intent = AgentIntent.absoluteTemperature(targetTemperature);
		context.clearPending();
		CommandExecutionResult command = executeClimateCommand(
				targetTemperature,
				idempotencyKey
		);
		context.recordCommand(command.commandId());
		contextRepository.saveAndFlush(context);
		return finishTurn(
				session,
				context,
				buildReply(command, targetTemperature),
				"CONFIRMATION",
				intent,
				CLIMATE_TOOL,
				command
		);
	}

	private AssistantTurnResponse finishTurn(
			AssistantSessionEntity session,
			AssistantSessionContextEntity context,
			String reply,
			String source,
			AgentIntent intent,
			String toolName,
			CommandExecutionResult command
	) {
		messageRepository.saveAndFlush(new AssistantMessageEntity(
				session.getId(),
				"ASSISTANT",
				reply,
				"TEXT",
				toolName,
				command == null ? null : command.commandId()
		));
		return new AssistantTurnResponse(
				session.getId(),
				reply,
				source,
				intent,
				toolName,
				command,
				context.getState().name()
		);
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
				messageRepository.findTop8BySessionIdOrderByCreatedAtDesc(sessionId)
		);
		Collections.reverse(messages);
		return messages.stream()
				.map(message -> new ConversationTurn(
						message.getMessageRole(),
						message.getContent()
				))
				.toList();
	}

	private int currentTemperature() {
		return vehicleControlService.getStatus(VEHICLE_ID)
				.state()
				.climate()
				.temperature();
	}

	private int resolveTemperature(AgentIntent intent, int currentTemperature) {
		if (intent.targetTemperature() != null) {
			return intent.targetTemperature();
		}
		return currentTemperature + intent.relativeDelta();
	}

	private boolean validTemperature(int temperature) {
		return temperature >= 16 && temperature <= 30;
	}

	private CommandExecutionResult executeClimateCommand(
			int temperature,
			String idempotencyKey
	) {
		CreateVehicleCommandRequest request = new CreateVehicleCommandRequest(
				CommandType.SET_CLIMATE_TEMPERATURE,
				objectMapper.createObjectNode().put("temperature", temperature)
		);
		return vehicleControlService.executeCommand(
				VEHICLE_ID,
				request,
				DEMO_USER,
				assistantIdempotencyKey(idempotencyKey)
		);
	}

	private JsonNode readPendingParameters(String parametersJson) {
		return parametersJson == null
				? objectMapper.createObjectNode()
				: objectMapper.readTree(parametersJson);
	}

	private String writePendingParameters(int temperature) {
		return objectMapper.createObjectNode()
				.put("temperature", temperature)
				.toString();
	}

	private String temperatureRangeReply() {
		return "空调温度必须在16到30摄氏度之间。";
	}

	private String assistantIdempotencyKey(String idempotencyKey) {
		if (idempotencyKey != null && !idempotencyKey.isBlank()) {
			return "assistant-" + idempotencyKey;
		}
		return "assistant-" + UUID.randomUUID();
	}

	private String buildReply(CommandExecutionResult command, int targetTemperature) {
		if (command.status() == CommandStatus.SUCCEEDED) {
			return "空调已设置为" + targetTemperature + "摄氏度。";
		}
		return "空调控制未完成：" + command.message();
	}
}
