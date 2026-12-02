package com.example.aismartcockpit.eval.repository;

import com.example.aismartcockpit.eval.entity.EvalTurnEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EvalTurnRepository extends JpaRepository<EvalTurnEntity, String> {

	int countBySessionId(String sessionId);

	int countByRunIdAndSessionId(String runId, String sessionId);

	List<EvalTurnEntity> findByRunIdOrderByCreatedAtAsc(String runId);

	Optional<EvalTurnEntity> findFirstBySessionIdOrderByCreatedAtDesc(
			String sessionId
	);
}
