package com.example.aismartcockpit.assistant.audit;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AssistantShadowAuditRepository
		extends JpaRepository<AssistantShadowAuditEntity, String> {

	List<AssistantShadowAuditEntity> findTop50ByOrderByCreatedAtDesc();
}
