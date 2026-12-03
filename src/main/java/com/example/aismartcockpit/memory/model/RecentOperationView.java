package com.example.aismartcockpit.memory.model;

public record RecentOperationView(
		String commandId,
		String commandType,
		String status,
		String description
) {
}
