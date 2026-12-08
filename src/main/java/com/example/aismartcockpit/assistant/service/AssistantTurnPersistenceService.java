package com.example.aismartcockpit.assistant.service;

import com.example.aismartcockpit.assistant.entity.AssistantMessageEntity;
import com.example.aismartcockpit.assistant.entity.AssistantSessionContextEntity;
import com.example.aismartcockpit.assistant.entity.AssistantSessionEntity;
import com.example.aismartcockpit.assistant.model.AgentAction;
import com.example.aismartcockpit.assistant.model.AssistantSessionResponse;
import com.example.aismartcockpit.assistant.model.ConversationTurn;
import com.example.aismartcockpit.assistant.repository.AssistantMessageRepository;
import com.example.aismartcockpit.assistant.repository.AssistantSessionContextRepository;
import com.example.aismartcockpit.assistant.repository.AssistantSessionRepository;
import com.example.aismartcockpit.command.model.CommandExecutionResult;
import com.example.aismartcockpit.command.model.CommandStatus;
import com.example.aismartcockpit.common.context.CockpitRequestContext;
import com.example.aismartcockpit.common.error.BusinessException;
import com.example.aismartcockpit.domain.model.DomainCard;
import com.example.aismartcockpit.memory.service.SessionSummaryService;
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

/**
 * Owns only the short transactions around an assistant turn.
 *
 * <p>No model, domain or device call is made from this service, which prevents
 * those slow operations from holding database connections.</p>
 */
@Service
public class AssistantTurnPersistenceService {

	private static final String WORKFLOW_TOOL = "vehicle_workflow";
	private static final Duration PENDING_TTL = Duration.ofMinutes(2);

	private final AssistantSessionRepository sessionRepository;
	private final AssistantSessionContextRepository contextRepository;
	private final AssistantMessageRepository messageRepository;
	private final SessionSummaryService sessionSummaryService;
	private final ObjectMapper objectMapper;

	public AssistantTurnPersistenceService(
			AssistantSessionRepository sessionRepository,
			AssistantSessionContextRepository contextRepository,
			AssistantMessageRepository messageRepository,
			SessionSummaryService sessionSummaryService,
			ObjectMapper objectMapper
	) {
		this.sessionRepository = sessionRepository;
		this.contextRepository = contextRepository;
		this.messageRepository = messageRepository;
		this.sessionSummaryService = sessionSummaryService;
		this.objectMapper = objectMapper;
	}

	@Transactional
	public AssistantSessionResponse createSession(CockpitRequestContext requestContext) {
		AssistantSessionEntity session = sessionRepository.saveAndFlush(
				new AssistantSessionEntity(
						requestContext.userId(),
						requestContext.vehicleId()
				)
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
	public String resolveSessionId(
			String sessionId,
			CockpitRequestContext requestContext
	) {
		if (sessionId == null || sessionId.isBlank()) {
			AssistantSessionEntity session = sessionRepository.saveAndFlush(
					new AssistantSessionEntity(
							requestContext.userId(),
							requestContext.vehicleId()
					)
			);
			contextRepository.saveAndFlush(
					new AssistantSessionContextEntity(session.getId())
			);
			return session.getId();
		}
		if (!sessionRepository.existsById(sessionId)) {
			throw new BusinessException(
					"SESSION_NOT_FOUND",
					"assistant session does not exist: " + sessionId,
					HttpStatus.NOT_FOUND
			);
		}
		return sessionId;
	}

	@Transactional
	public PreparedTurn prepareTurn(String sessionId, String message) {
		AssistantSessionContextEntity context = contextRepository
				.findForUpdate(sessionId)
				.orElseGet(() -> contextRepository.saveAndFlush(
						new AssistantSessionContextEntity(sessionId)
				));
		boolean pendingExpired = context.hasPendingAction()
				&& context.pendingExpired(LocalDateTime.now());
		if (pendingExpired) {
			context.clearPending();
			contextRepository.saveAndFlush(context);
		}

		List<ConversationTurn> recentMessages = recentConversation(sessionId);
		AssistantMessageEntity userMessage = messageRepository.saveAndFlush(
				new AssistantMessageEntity(
						sessionId,
						"USER",
						message,
						"TEXT",
						null,
						null
				)
		);
		JsonNode pendingParameters = context.getPendingParametersJson() == null
				? objectMapper.createObjectNode()
				: objectMapper.readTree(context.getPendingParametersJson());

		return new PreparedTurn(
				sessionId,
				userMessage.getId(),
				pendingExpired,
				context.hasPendingAction(),
				context.getPendingTool(),
				pendingParameters,
				recentMessages
		);
	}

	@Transactional
	public String commitTurn(
			String sessionId,
			String reply,
			String toolName,
			CommandExecutionResult lastCommand,
			List<DomainCard> cards,
			boolean clearPending,
			List<AgentAction> proposedActions
	) {
		AssistantSessionContextEntity context = contextRepository
				.findForUpdate(sessionId)
				.orElseGet(() -> contextRepository.saveAndFlush(
						new AssistantSessionContextEntity(sessionId)
				));

		if (clearPending) {
			context.clearPending();
		}
		if (proposedActions != null && !proposedActions.isEmpty()) {
			context.awaitConfirmation(
					WORKFLOW_TOOL,
					objectMapper.writeValueAsString(proposedActions),
					LocalDateTime.now().plus(PENDING_TTL)
			);
		}
		if (lastCommand != null) {
			context.recordCommand(lastCommand.commandId());
			if (lastCommand.status() == CommandStatus.SUCCEEDED) {
				context.recordSuccessfulCommand(lastCommand.commandId());
			}
		}
		if (cards != null && !cards.isEmpty()) {
			context.recordPresentedItems(
					cards.getFirst().type(),
					writeActiveItems(cards),
					0
			);
		}
		contextRepository.saveAndFlush(context);

		messageRepository.saveAndFlush(new AssistantMessageEntity(
				sessionId,
				"ASSISTANT",
				reply,
				"TEXT",
				toolName,
				lastCommand == null ? null : lastCommand.commandId()
		));
		sessionSummaryService.updateIfNeeded(sessionId);
		return context.getState().name();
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

	public record PreparedTurn(
			String sessionId,
			String userMessageId,
			boolean pendingExpired,
			boolean hasPendingAction,
			String pendingTool,
			JsonNode pendingParameters,
			List<ConversationTurn> recentMessages
	) {
	}
}
