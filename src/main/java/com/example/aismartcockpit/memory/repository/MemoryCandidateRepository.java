package com.example.aismartcockpit.memory.repository;

import com.example.aismartcockpit.memory.entity.MemoryCandidateEntity;
import com.example.aismartcockpit.memory.model.CandidateStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MemoryCandidateRepository
		extends JpaRepository<MemoryCandidateEntity, String> {

	List<MemoryCandidateEntity> findByUserIdAndStatusOrderByUpdatedAtDesc(
			String userId,
			CandidateStatus status
	);

	Optional<MemoryCandidateEntity> findByIdAndUserId(String id, String userId);
}
