package com.example.aismartcockpit.assistant.repository;

import com.example.aismartcockpit.assistant.entity.AssistantMessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssistantMessageRepository
		extends JpaRepository<AssistantMessageEntity, String> {
}
