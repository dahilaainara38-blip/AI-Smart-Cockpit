package com.example.aismartcockpit.vehicle.repository;

import com.example.aismartcockpit.vehicle.entity.VehicleEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VehicleRepository extends JpaRepository<VehicleEntity, String> {
}
