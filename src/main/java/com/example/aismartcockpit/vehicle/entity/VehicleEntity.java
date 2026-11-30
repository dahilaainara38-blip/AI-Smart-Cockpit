package com.example.aismartcockpit.vehicle.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "vehicle")
public class VehicleEntity {

	@Id
	@Column(name = "id", length = 32)
	private String id;

	@Column(name = "vehicle_name", nullable = false, length = 128)
	private String vehicleName;

	@Column(name = "vehicle_type", nullable = false, length = 64)
	private String vehicleType;

	@Column(name = "status", nullable = false, length = 32)
	private String status;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt;

	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;

	protected VehicleEntity() {
	}

	public String getId() {
		return id;
	}

	public String getVehicleName() {
		return vehicleName;
	}

	public String getVehicleType() {
		return vehicleType;
	}

	public String getStatus() {
		return status;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}
}
