package com.example.aismartcockpit.memory.service;

import com.example.aismartcockpit.assistant.entity.AssistantMessageEntity;
import com.example.aismartcockpit.assistant.repository.AssistantMessageRepository;
import com.example.aismartcockpit.memory.entity.AssistantSessionSummaryEntity;
import com.example.aismartcockpit.memory.repository.AssistantSessionSummaryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

@Service
public class SessionSummaryService {

	private static final int RECENT_MESSAGE_COUNT = 20;
	private static final int SUMMARY_BATCH_MESSAGES = 10;
	private static final int MAX_FACTS = 14;
	private static final int MAX_FACT_CHARS = 180;

	private final AssistantMessageRepository messageRepository;
	private final AssistantSessionSummaryRepository summaryRepository;
	private final ObjectMapper objectMapper;

	public SessionSummaryService(
			AssistantMessageRepository messageRepository,
			AssistantSessionSummaryRepository summaryRepository,
			ObjectMapper objectMapper
	) {
		this.messageRepository = messageRepository;
		this.summaryRepository = summaryRepository;
		this.objectMapper = objectMapper;
	}

	@Transactional
	public void updateIfNeeded(String sessionId) {
		List<AssistantMessageEntity> messages =
				messageRepository.findBySessionIdOrderByCreatedAtAsc(sessionId);
		if (messages.size() <= RECENT_MESSAGE_COUNT) {
			return;
		}

		AssistantSessionSummaryEntity existing =
				summaryRepository.findById(sessionId).orElse(null);
		int start = startIndex(messages, existing);
		int cutoff = messages.size() - RECENT_MESSAGE_COUNT;
		if (cutoff <= start) {
			return;
		}
		int unsummarizedCount = cutoff - start;
		if (existing != null && unsummarizedCount < SUMMARY_BATCH_MESSAGES) {
			return;
		}

		List<String> facts = new ArrayList<>(readFacts(existing));
		for (int index = start; index < cutoff; index++) {
			AssistantMessageEntity message = messages.get(index);
			if ("USER".equals(message.getMessageRole())) {
				facts.add("用户：" + trim(message.getContent()));
			}
			else if ("ASSISTANT".equals(message.getMessageRole())) {
				String operation = message.getCommandId() == null
						? ""
						: "（已执行 " + message.getToolName() + "）";
				facts.add("助手：" + trim(message.getContent()) + operation);
			}
		}
		if (facts.size() > MAX_FACTS) {
			facts = new ArrayList<>(facts.subList(
					facts.size() - MAX_FACTS,
					facts.size()
			));
		}

		SummaryDocument document = new SummaryDocument(
				facts,
				countTurns(messages, cutoff)
		);
		String summaryJson = writeJson(document);
		int estimatedTokens = Math.max(1, summaryJson.length() / 4);
		String throughMessageId = messages.get(cutoff - 1).getId();
		if (existing == null) {
			summaryRepository.saveAndFlush(new AssistantSessionSummaryEntity(
					sessionId,
					summaryJson,
					throughMessageId,
					document.throughTurn(),
					estimatedTokens
			));
		}
		else {
			existing.update(
					summaryJson,
					throughMessageId,
					document.throughTurn(),
					estimatedTokens
			);
			summaryRepository.saveAndFlush(existing);
		}
	}

	@Transactional(readOnly = true)
	public String summaryText(String sessionId) {
		return summaryRepository.findById(sessionId)
				.map(AssistantSessionSummaryEntity::getSummaryJson)
				.map(this::readFactsJson)
				.map(facts -> String.join("；", facts))
				.orElse("");
	}

	private int startIndex(
			List<AssistantMessageEntity> messages,
			AssistantSessionSummaryEntity existing
	) {
		if (existing == null || existing.getThroughMessageId() == null) {
			return 0;
		}
		for (int index = 0; index < messages.size(); index++) {
			if (existing.getThroughMessageId().equals(messages.get(index).getId())) {
				return index + 1;
			}
		}
		return 0;
	}

	private int countTurns(
			List<AssistantMessageEntity> messages,
			int cutoff
	) {
		return (int) messages.subList(0, cutoff)
				.stream()
				.filter(message -> "ASSISTANT".equals(message.getMessageRole()))
				.count();
	}

	private List<String> readFacts(AssistantSessionSummaryEntity entity) {
		if (entity == null || entity.getSummaryJson() == null) {
			return List.of();
		}
		return readFactsJson(entity.getSummaryJson());
	}

	private List<String> readFactsJson(String summaryJson) {
		try {
			JsonNode root = objectMapper.readTree(summaryJson);
			List<String> facts = new ArrayList<>();
			for (JsonNode fact : root.path("facts")) {
				facts.add(fact.asString());
			}
			return facts;
		}
		catch (JacksonException exception) {
			throw new IllegalStateException(
					"invalid session summary JSON",
					exception
			);
		}
	}

	private String writeJson(SummaryDocument document) {
		try {
			return objectMapper.writeValueAsString(document);
		}
		catch (JacksonException exception) {
			throw new IllegalStateException(
					"could not serialize session summary",
					exception
			);
		}
	}

	private String trim(String value) {
		String normalized = value == null
				? ""
				: value.replaceAll("\\s+", " ").trim();
		if (normalized.length() <= MAX_FACT_CHARS) {
			return normalized;
		}
		return normalized.substring(0, MAX_FACT_CHARS) + "…";
	}

	private record SummaryDocument(
			List<String> facts,
			int throughTurn
	) {
	}
}
