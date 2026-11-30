package com.example.aismartcockpit.device.repository;

import com.example.aismartcockpit.device.entity.VehicleStateSnapshotEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface VehicleStateSnapshotRepository
		extends JpaRepository<VehicleStateSnapshotEntity, String> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select state from VehicleStateSnapshotEntity state where state.vehicleId = :vehicleId")
	Optional<VehicleStateSnapshotEntity> findForUpdate(@Param("vehicleId") String vehicleId);
}
