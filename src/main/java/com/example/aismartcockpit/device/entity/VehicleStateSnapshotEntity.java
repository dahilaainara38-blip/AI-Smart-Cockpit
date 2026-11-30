package com.example.aismartcockpit.device.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "vehicle_state_snapshot")
public class VehicleStateSnapshotEntity {

	@Id
	@Column(name = "vehicle_id", length = 32)
	private String vehicleId;

	@Column(name = "state_json", nullable = false, columnDefinition = "LONGTEXT")
	private String stateJson;

	@Column(name = "state_version", nullable = false)
	private long stateVersion;

	@Column(name = "updated_at", nullable = false)
	private LocalDateTime updatedAt;

	protected VehicleStateSnapshotEntity() {
	}

	public void updateState(String stateJson) {
		this.stateJson = stateJson;
		this.stateVersion++;
		this.updatedAt = LocalDateTime.now();
	}

	public String getVehicleId() {
		return vehicleId;
	}

	public String getStateJson() {
		return stateJson;
	}

	public long getStateVersion() {
		return stateVersion;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}
}
