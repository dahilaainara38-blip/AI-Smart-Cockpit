package com.example.aismartcockpit.assistant.service;

import com.example.aismartcockpit.assistant.entity.AssistantMessageEntity;
import com.example.aismartcockpit.assistant.entity.AssistantSessionEntity;
import com.example.aismartcockpit.assistant.interpreter.IntentInterpreter;
import com.example.aismartcockpit.assistant.model.AgentIntent;
import com.example.aismartcockpit.assistant.model.AgentIntentType;
import com.example.aismartcockpit.assistant.model.AssistantSessionResponse;
import com.example.aismartcockpit.assistant.model.AssistantTurnResponse;
import com.example.aismartcockpit.assistant.model.InterpretationResult;
import com.example.aismartcockpit.assistant.repository.AssistantMessageRepository;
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
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

@Service
public class AssistantService {

	private static final String DEMO_USER = "demo-user";
	private static final String VEHICLE_ID = "CAR-001";
	private static final String CLIMATE_TOOL = "set_climate_temperature";

	private final IntentInterpreter intentInterpreter;
	private final VehicleControlService vehicleControlService;
	private final AssistantSessionRepository sessionRepository;
	private final AssistantMessageRepository messageRepository;
	private final ObjectMapper objectMapper;

	public AssistantService(
			IntentInterpreter intentInterpreter,
			VehicleControlService vehicleControlService,
			AssistantSessionRepository sessionRepository,
			AssistantMessageRepository messageRepository,
			ObjectMapper objectMapper
	) {
		this.intentInterpreter = intentInterpreter;
		this.vehicleControlService = vehicleControlService;
		this.sessionRepository = sessionRepository;
		this.messageRepository = messageRepository;
		this.objectMapper = objectMapper;
	}

	@Transactional
	public AssistantSessionResponse createSession() {
		AssistantSessionEntity session = sessionRepository.saveAndFlush(
				new AssistantSessionEntity(DEMO_USER, VEHICLE_ID)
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
		messageRepository.saveAndFlush(new AssistantMessageEntity(
				session.getId(),
				"USER",
				message,
				"TEXT",
				null,
				null
		));

		InterpretationResult interpretation = intentInterpreter.interpret(message);
		AgentIntent intent = interpretation.intent();
		String reply;
		String toolName = null;
		CommandExecutionResult command = null;

		if (intent.type() == AgentIntentType.SET_CLIMATE_TEMPERATURE) {
			int targetTemperature = resolveTemperature(intent);
			if (targetTemperature < 16 || targetTemperature > 30) {
				reply = "空调温度必须在16到30摄氏度之间。";
			}
			else {
				CreateVehicleCommandRequest request = new CreateVehicleCommandRequest(
						CommandType.SET_CLIMATE_TEMPERATURE,
						objectMapper.createObjectNode()
								.put("temperature", targetTemperature)
				);
				command = vehicleControlService.executeCommand(
						VEHICLE_ID,
						request,
						DEMO_USER,
						assistantIdempotencyKey(idempotencyKey)
				);
				toolName = CLIMATE_TOOL;
				reply = buildReply(command, targetTemperature);
			}
		}
		else {
			reply = "目前可以控制空调温度，例如“把空调调到24度”。";
		}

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
				interpretation.source(),
				intent,
				toolName,
				command
		);
	}

	private AssistantSessionEntity findOrCreateSession(String sessionId) {
		if (sessionId == null || sessionId.isBlank()) {
			return sessionRepository.saveAndFlush(
					new AssistantSessionEntity(DEMO_USER, VEHICLE_ID)
			);
		}
		return sessionRepository.findById(sessionId)
				.orElseThrow(() -> new BusinessException(
						"SESSION_NOT_FOUND",
						"assistant session does not exist: " + sessionId,
						HttpStatus.NOT_FOUND
				));
	}

	private int resolveTemperature(AgentIntent intent) {
		if (intent.targetTemperature() != null) {
			return intent.targetTemperature();
		}
		int currentTemperature = vehicleControlService.getStatus(VEHICLE_ID)
				.state()
				.climate()
				.temperature();
		return currentTemperature + intent.relativeDelta();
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
