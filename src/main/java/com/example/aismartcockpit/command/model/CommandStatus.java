package com.example.aismartcockpit.command.model;

public enum CommandStatus {
	CREATED,
	VALIDATING,
	QUEUED,
	DISPATCHED,
	EXECUTING,
	SUCCEEDED,
	FAILED,
	TIMEOUT,
	REJECTED,
	CANCELLED
}
