package com.example.aismartcockpit.command.entity;

import com.example.aismartcockpit.command.model.CommandStatus;
import com.example.aismartcockpit.command.model.CommandType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "vehicle_command")
public class VehicleCommandEntity {

	@Id
	@Column(name = "command_id", length = 64)
	private String commandId;

	@Column(name = "vehicle_id", nullable = false, length = 32)
	private String vehicleId;

	@Column(name = "requested_by", nullable = false, length = 64)
	private String requestedBy;

	@Enumerated(EnumType.STRING)
	@Column(name = "command_type", nullable = false, length = 64)
	private CommandType commandType;

	@Column(name = "parameters_json", nullable = false, columnDefinition = "LONGTEXT")
	private String parametersJson;

	@Enumerated(EnumType.STRING)
	@Column(name = "status", nullable = false, length = 32)
	private CommandStatus status;

	@Column(name = "result_json", columnDefinition = "LONGTEXT")
	private String resultJson;

	@Column(name = "error_code", length = 64)
	private String errorCode;

	@Column(name = "error_message", length = 512)
	private String errorMessage;

	@Column(name = "idempotency_key", length = 128)
	private String idempotencyKey;

	@Column(name = "idempotency_payload_hash", length = 64)
	private String idempotencyPayloadHash;

	@Column(name = "created_at", nullable = false)
	private LocalDateTime createdAt;

	@Column(name = "completed_at")
	private LocalDateTime completedAt;

	protected VehicleCommandEntity() {
	}

	public VehicleCommandEntity(
			String commandId,
			String vehicleId,
			String requestedBy,
			CommandType commandType,
			String parametersJson,
			String idempotencyKey,
			String idempotencyPayloadHash
	) {
		this.commandId = commandId;
		this.vehicleId = vehicleId;
		this.requestedBy = requestedBy;
		this.commandType = commandType;
		this.parametersJson = parametersJson;
		this.idempotencyKey = idempotencyKey;
		this.idempotencyPayloadHash = idempotencyPayloadHash;
		this.status = CommandStatus.CREATED;
		this.createdAt = LocalDateTime.now();
	}

	public void markExecuting() {
		this.status = CommandStatus.EXECUTING;
	}

	public void markSucceeded(String resultJson) {
		this.status = CommandStatus.SUCCEEDED;
		this.resultJson = resultJson;
		this.completedAt = LocalDateTime.now();
	}

	public void markFailed(String code, String message) {
		this.status = CommandStatus.FAILED;
		this.errorCode = code;
		this.errorMessage = message;
		this.completedAt = LocalDateTime.now();
	}

	public String getCommandId() {
		return commandId;
	}

	public String getVehicleId() {
		return vehicleId;
	}

	public String getRequestedBy() {
		return requestedBy;
	}

	public CommandType getCommandType() {
		return commandType;
	}

	public String getParametersJson() {
		return parametersJson;
	}

	public CommandStatus getStatus() {
		return status;
	}

	public String getResultJson() {
		return resultJson;
	}

	public String getErrorCode() {
		return errorCode;
	}

	public String getErrorMessage() {
		return errorMessage;
	}

	public String getIdempotencyKey() {
		return idempotencyKey;
	}

	public String getIdempotencyPayloadHash() {
		return idempotencyPayloadHash;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public LocalDateTime getCompletedAt() {
		return completedAt;
	}
}
