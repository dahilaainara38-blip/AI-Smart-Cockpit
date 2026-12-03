package com.example.aismartcockpit.memory.repository;

import com.example.aismartcockpit.memory.entity.AssistantSessionSummaryEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssistantSessionSummaryRepository
		extends JpaRepository<AssistantSessionSummaryEntity, String> {
}
