package com.example.aismartcockpit.assistant.repository;

import com.example.aismartcockpit.assistant.entity.AssistantSessionContextEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AssistantSessionContextRepository
		extends JpaRepository<AssistantSessionContextEntity, String> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select context
			from AssistantSessionContextEntity context
			where context.sessionId = :sessionId
			""")
	Optional<AssistantSessionContextEntity> findForUpdate(
			@Param("sessionId") String sessionId
	);
}
