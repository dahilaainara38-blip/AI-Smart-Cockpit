package com.example.aismartcockpit.assistant.repository;

import com.example.aismartcockpit.assistant.entity.AssistantSessionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssistantSessionRepository
		extends JpaRepository<AssistantSessionEntity, String> {
}
