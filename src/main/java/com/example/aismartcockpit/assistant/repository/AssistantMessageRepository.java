package com.example.aismartcockpit.assistant.repository;

import com.example.aismartcockpit.assistant.entity.AssistantMessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface AssistantMessageRepository
		extends JpaRepository<AssistantMessageEntity, String> {

	List<AssistantMessageEntity> findTop8BySessionIdOrderByCreatedAtDesc(
			String sessionId
	);

	List<AssistantMessageEntity> findTop20BySessionIdOrderByCreatedAtDesc(
			String sessionId
	);

	List<AssistantMessageEntity> findBySessionIdOrderByCreatedAtAsc(
			String sessionId
	);

	List<AssistantMessageEntity> findTop20BySessionIdAndCommandIdIsNotNullOrderByCreatedAtDesc(
			String sessionId
	);

	long countBySessionId(String sessionId);

	List<AssistantMessageEntity> findBySessionIdAndCreatedAtAfterOrderByCreatedAtAsc(
			String sessionId,
			LocalDateTime createdAt
	);

	long deleteBySessionId(String sessionId);
}
