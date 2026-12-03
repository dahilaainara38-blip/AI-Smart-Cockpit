package com.example.aismartcockpit.memory.repository;

import com.example.aismartcockpit.memory.entity.UserMemorySettingsEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserMemorySettingsRepository
		extends JpaRepository<UserMemorySettingsEntity, String> {
}
