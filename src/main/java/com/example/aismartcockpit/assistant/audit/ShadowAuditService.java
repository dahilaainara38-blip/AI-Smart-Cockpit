package com.example.aismartcockpit.assistant.audit;

import com.example.aismartcockpit.assistant.entity.AssistantMessageEntity;
import com.example.aismartcockpit.assistant.model.AssistantTurnResponse;
import com.example.aismartcockpit.assistant.repository.AssistantMessageRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

@Service
public class ShadowAuditService {

	private static final Logger log = LoggerFactory.getLogger(
			ShadowAuditService.class
	);

	private final AssistantShadowAuditRepository auditRepository;
	private final AssistantMessageRepository messageRepository;
	private final ObjectProvider<ShadowCritic> criticProvider;
	private final ShadowAuditPolicy policy;
	private final ObjectMapper objectMapper;
	private final Executor executor;
	private final String modelName;

	public ShadowAuditService(
			AssistantShadowAuditRepository auditRepository,
			AssistantMessageRepository messageRepository,
			ObjectProvider<ShadowCritic> criticProvider,
			ShadowAuditPolicy policy,
			ObjectMapper objectMapper,
			@Qualifier("shadowAuditExecutor") Executor executor,
			@Value("${spring.ai.deepseek.chat.model:deepseek-flash}")
			String modelName
	) {
		this.auditRepository = auditRepository;
		this.messageRepository = messageRepository;
		this.criticProvider = criticProvider;
		this.policy = policy;
		this.objectMapper = objectMapper;
		this.executor = executor;
		this.modelName = modelName;
	}

	public void schedule(String userMessage, AssistantTurnResponse response) {
		if (!policy.shouldAudit(response)
				|| criticProvider.getIfAvailable() == null) {
			return;
		}
		try {
			executor.execute(() -> review(userMessage, response));
		}
		catch (RejectedExecutionException exception) {
			log.warn("shadow audit queue is full; audit skipped", exception);
		}
	}

	public List<ShadowAuditView> recent() {
		return auditRepository.findTop50ByOrderByCreatedAtDesc()
				.stream()
				.map(ShadowAuditView::from)
				.toList();
	}

	private void review(String userMessage, AssistantTurnResponse response) {
		long started = System.nanoTime();
		AssistantShadowAuditEntity audit;
		try {
			audit = auditRepository.saveAndFlush(
					new AssistantShadowAuditEntity(
							response.sessionId(),
							userMessage,
							response.interpreter(),
							response.intent().type().name(),
							objectMapper.writeValueAsString(response.intent()),
							objectMapper.writeValueAsString(
									response.commands().stream()
											.map(command -> command.commandId())
											.toList()
							),
							policy.classifyRisk(response),
							modelName
					)
			);
		}
		catch (RuntimeException exception) {
			log.warn("could not create shadow audit record", exception);
			return;
		}

		try {
			ShadowCritic critic = criticProvider.getIfAvailable();
			if (critic == null) {
				throw new IllegalStateException("shadow critic is unavailable");
			}
			ShadowCriticResult result = critic.review(
					new ShadowCriticRequest(
							userMessage,
							recentConversation(response.sessionId()),
							response.interpreter(),
							response.intent().type().name(),
							audit.getSelectedActionsJson(),
							response.reply(),
							response.sessionState()
					)
			);
			audit.complete(result, elapsedMillis(started));
		}
		catch (RuntimeException exception) {
			audit.fail(
					exception.getClass().getSimpleName() + ": "
							+ exception.getMessage(),
					elapsedMillis(started)
			);
		}
		auditRepository.saveAndFlush(audit);
	}

	private String recentConversation(String sessionId) {
		List<AssistantMessageEntity> messages = messageRepository
				.findTop20BySessionIdOrderByCreatedAtDesc(sessionId)
				.reversed();
		return messages.stream()
				.map(message -> message.getMessageRole()
						+ ": " + message.getContent())
				.reduce((left, right) -> left + "\n" + right)
				.orElse("");
	}

	private long elapsedMillis(long started) {
		return (System.nanoTime() - started) / 1_000_000;
	}
}
