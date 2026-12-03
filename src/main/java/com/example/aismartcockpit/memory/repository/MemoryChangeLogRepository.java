package com.example.aismartcockpit.memory.repository;

import com.example.aismartcockpit.memory.entity.MemoryChangeLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemoryChangeLogRepository
		extends JpaRepository<MemoryChangeLogEntity, String> {
}
