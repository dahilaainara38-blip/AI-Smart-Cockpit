package com.example.aismartcockpit.command.repository;

import com.example.aismartcockpit.command.entity.VehicleCommandEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface VehicleCommandRepository extends JpaRepository<VehicleCommandEntity, String> {

	Optional<VehicleCommandEntity> findByVehicleIdAndIdempotencyKey(
			String vehicleId,
			String idempotencyKey
	);

	long countByVehicleIdAndIdempotencyKey(
			String vehicleId,
			String idempotencyKey
	);
}
