package com.example.aismartcockpit.memory.repository;

import com.example.aismartcockpit.memory.entity.UserMemoryEntity;
import com.example.aismartcockpit.memory.model.MemoryStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserMemoryRepository
		extends JpaRepository<UserMemoryEntity, String> {

	Optional<UserMemoryEntity> findByUserIdAndVehicleIdAndMemoryKey(
			String userId,
			String vehicleId,
			String memoryKey
	);

	List<UserMemoryEntity> findByUserIdAndStatusOrderByUpdatedAtDesc(
			String userId,
			MemoryStatus status
	);

	Optional<UserMemoryEntity> findByIdAndUserId(String id, String userId);
}
