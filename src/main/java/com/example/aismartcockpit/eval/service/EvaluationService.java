package com.example.aismartcockpit.eval.service;

import com.example.aismartcockpit.assistant.entity.AssistantSessionContextEntity;
import com.example.aismartcockpit.assistant.model.AgentIntent;
import com.example.aismartcockpit.assistant.model.AssistantTurnResponse;
import com.example.aismartcockpit.assistant.repository.AssistantMessageRepository;
import com.example.aismartcockpit.assistant.repository.AssistantSessionContextRepository;
import com.example.aismartcockpit.assistant.repository.AssistantSessionRepository;
import com.example.aismartcockpit.assistant.service.AssistantService;
import com.example.aismartcockpit.common.error.BusinessException;
import com.example.aismartcockpit.eval.entity.EvalModelCallEntity;
import com.example.aismartcockpit.eval.entity.EvalTurnEntity;
import com.example.aismartcockpit.eval.model.EvalFaultConfig;
import com.example.aismartcockpit.eval.model.EvalMessage;
import com.example.aismartcockpit.eval.model.EvalModelCall;
import com.example.aismartcockpit.eval.model.EvalRunResponse;
import com.example.aismartcockpit.eval.model.EvalToolCall;
import com.example.aismartcockpit.eval.model.EvalTurnRequest;
import com.example.aismartcockpit.eval.model.EvalTurnResponse;
import com.example.aismartcockpit.eval.repository.EvalModelCallRepository;
import com.example.aismartcockpit.eval.repository.EvalTurnRepository;
import com.example.aismartcockpit.eval.trace.EvalTraceContext;
import com.example.aismartcockpit.vehicle.model.VehicleStatusResponse;
import com.example.aismartcockpit.vehicle.service.VehicleControlService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class EvaluationService {

	private static final String VEHICLE_ID = "CAR-001";

	private final AssistantService assistantService;
	private final VehicleControlService vehicleControlService;
	private final AssistantSessionRepository sessionRepository;
	private final AssistantSessionContextRepository contextRepository;
	private final AssistantMessageRepository messageRepository;
	private final EvalTurnRepository evalTurnRepository;
	private final EvalModelCallRepository modelCallRepository;
	private final ObjectMapper objectMapper;

	public EvaluationService(
			AssistantService assistantService,
			VehicleControlService vehicleControlService,
			AssistantSessionRepository sessionRepository,
			AssistantSessionContextRepository contextRepository,
			AssistantMessageRepository messageRepository,
			EvalTurnRepository evalTurnRepository,
			EvalModelCallRepository modelCallRepository,
			ObjectMapper objectMapper
	) {
		this.assistantService = assistantService;
		this.vehicleControlService = vehicleControlService;
		this.sessionRepository = sessionRepository;
		this.contextRepository = contextRepository;
		this.messageRepository = messageRepository;
		this.evalTurnRepository = evalTurnRepository;
		this.modelCallRepository = modelCallRepository;
		this.objectMapper = objectMapper;
	}

	public EvalTurnResponse handleTurn(EvalTurnRequest request) {
		String runId = request.runId() == null || request.runId().isBlank()
				? "RUN-" + UUID.randomUUID()
				: request.runId();
		List<EvalFaultConfig> configuredFaults = request.faults() == null
				? List.of()
				: List.copyOf(request.faults());
		EvalTraceContext.start(runId, request.sessionId(), configuredFaults);
		long started = System.nanoTime();
		LocalDateTime occurredAt = LocalDateTime.now();
		AssistantTurnResponse assistantResponse = null;
		RuntimeException failure = null;
		try {
			assistantResponse = assistantService.handleTurn(
					request.query(),
					request.sessionId(),
					"eval-" + UUID.randomUUID()
			);
			EvalTraceContext.updateSessionId(
					assistantResponse.sessionId()
			);
		}
		catch (RuntimeException exception) {
			failure = exception;
		}
		finally {
			EvalTraceContext.TraceState trace = EvalTraceContext.current();
			try {
				return persistAndBuildResponse(
						request,
						runId,
						configuredFaults,
						assistantResponse,
						failure,
						trace,
						started,
						occurredAt
				);
			}
			finally {
				EvalTraceContext.clear();
			}
		}
	}

	public EvalTurnResponse getTurn(String turnId) {
		EvalTurnEntity entity = evalTurnRepository.findById(turnId)
				.orElseThrow(() -> new BusinessException(
						"EVAL_TURN_NOT_FOUND",
						"evaluation turn does not exist: " + turnId,
						HttpStatus.NOT_FOUND
				));
		try {
			return objectMapper.readValue(
					entity.getResponseJson(),
					EvalTurnResponse.class
			);
		}
		catch (JacksonException exception) {
			throw new IllegalStateException("invalid stored evaluation response", exception);
		}
	}

	public EvalRunResponse getRun(String runId) {
		List<EvalTurnResponse> turns = evalTurnRepository
				.findByRunIdOrderByCreatedAtAsc(runId)
				.stream()
				.map(EvalTurnEntity::getId)
				.map(this::getTurn)
				.toList();
		if (turns.isEmpty()) {
			throw new BusinessException(
					"EVAL_RUN_NOT_FOUND",
					"evaluation run does not exist: " + runId,
					HttpStatus.NOT_FOUND
			);
		}
		return new EvalRunResponse(runId, turns);
	}

	@Transactional
	public void resetSession(String sessionId) {
		if (!sessionRepository.existsById(sessionId)) {
			throw new BusinessException(
					"SESSION_NOT_FOUND",
					"assistant session does not exist: " + sessionId,
					HttpStatus.NOT_FOUND
			);
		}
		messageRepository.deleteBySessionId(sessionId);
		contextRepository.findById(sessionId)
				.ifPresent(context -> {
					context.clearPending();
					contextRepository.saveAndFlush(context);
				});
	}

	private EvalTurnResponse persistAndBuildResponse(
			EvalTurnRequest request,
			String runId,
			List<EvalFaultConfig> configuredFaults,
			AssistantTurnResponse assistantResponse,
			RuntimeException failure,
			EvalTraceContext.TraceState trace,
			long started,
			LocalDateTime occurredAt
	) {
		String sessionId = trace != null && trace.sessionId() != null
				? trace.sessionId()
				: request.sessionId();
		if (sessionId == null || sessionId.isBlank()) {
			sessionId = "EVAL-SESSION-UNKNOWN";
		}
		List<EvalToolCall> toolCalls = trace == null
				? List.of()
				: trace.toolCalls();
		List<EvalModelCall> modelCalls = trace == null
				? List.of()
				: trace.modelCalls();
		int inputTokens = modelCalls.stream()
				.mapToInt(call -> nullToZero(call.inputTokens()))
				.sum();
		int outputTokens = modelCalls.stream()
				.mapToInt(call -> nullToZero(call.outputTokens()))
				.sum();
		String reply = assistantResponse != null
				? assistantResponse.reply()
				: "评测执行失败：" + safeMessage(failure);
		String spokenText = assistantResponse == null
				|| assistantResponse.spokenText() == null
				|| assistantResponse.spokenText().isBlank()
				? toSpokenText(reply)
				: assistantResponse.spokenText();
		String status = failure != null
				|| toolCalls.stream().anyMatch(call ->
						"FAILED".equals(call.status()))
				? "FAILED"
				: "SUCCEEDED";
		String turnId = "EVAL-" + UUID.randomUUID();
		int turnIndex = sessionId == null
				? 1
				: evalTurnRepository.countByRunIdAndSessionId(runId, sessionId) + 1;
		List<EvalFaultConfig> faultsApplied = configuredFaults.stream()
				.filter(fault -> trace != null
						&& !trace.configuredFaults().contains(fault))
				.toList();
		VehicleStatusResponse vehicle = readVehicleSafely();

		EvalTurnResponse response = new EvalTurnResponse(
				turnId,
				runId,
				sessionId,
				turnIndex,
				request.query(),
				reply,
				spokenText,
				status,
				assistantResponse == null
						? "EVAL_FAILED"
						: assistantResponse.interpreter(),
				assistantResponse == null
						? AgentIntent.unsupported()
						: assistantResponse.intent(),
				toolCalls,
				modelCalls,
				modelCalls.size(),
				inputTokens,
				outputTokens,
				faultsApplied,
				assistantResponse == null
						? List.of()
						: assistantResponse.cards(),
				vehicle,
				elapsedMillis(started),
				occurredAt
		);
		persistTurn(response);
		return response;
	}

	private void persistTurn(EvalTurnResponse response) {
		List<EvalMessage> messages = response.modelCalls()
				.stream()
				.flatMap(call -> call.messages().stream())
				.toList();
		try {
			evalTurnRepository.saveAndFlush(new EvalTurnEntity(
					response.turnId(),
					response.runId(),
					response.sessionId(),
					response.turn(),
					response.query(),
					response.reply(),
					response.spokenText(),
					response.status(),
					response.interpreter(),
					objectMapper.writeValueAsString(response.faultsApplied()),
					objectMapper.writeValueAsString(response.toolCalls()),
					objectMapper.writeValueAsString(response.modelCalls()),
					objectMapper.writeValueAsString(messages),
					objectMapper.writeValueAsString(response),
					response.llmCallCount(),
					response.inputTokens(),
					response.outputTokens(),
					response.durationMs(),
					response.occurredAt()
			));
			for (EvalModelCall call : response.modelCalls()) {
				modelCallRepository.save(new EvalModelCallEntity(
						"EVAL-MODEL-" + UUID.randomUUID(),
						response.turnId(),
						call.callIndex(),
						call.model(),
						objectMapper.writeValueAsString(call.messages()),
						nullToZero(call.inputTokens()),
						nullToZero(call.outputTokens()),
						call.status(),
						call.errorType(),
						call.durationMs(),
						response.occurredAt()
				));
			}
			modelCallRepository.flush();
		}
		catch (JacksonException exception) {
			throw new IllegalStateException("could not serialize evaluation data", exception);
		}
	}

	private VehicleStatusResponse readVehicleSafely() {
		try {
			return vehicleControlService.getStatus(VEHICLE_ID);
		}
		catch (RuntimeException exception) {
			return null;
		}
	}

	private String toSpokenText(String text) {
		String spoken = text
				.replaceAll("```[\\s\\S]*?```", " ")
				.replaceAll("[#*_`>\\[\\]{}]", " ")
				.replaceAll("\\s+", " ")
				.trim();
		return spoken.isEmpty() ? "操作已完成。" : spoken;
	}

	private int nullToZero(Integer value) {
		return value == null ? 0 : value;
	}

	private long elapsedMillis(long started) {
		return (System.nanoTime() - started) / 1_000_000;
	}

	private String safeMessage(Throwable error) {
		return error == null || error.getMessage() == null
				? "unknown error"
				: error.getMessage();
	}
}
