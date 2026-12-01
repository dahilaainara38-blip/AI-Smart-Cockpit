package com.example.aismartcockpit.websocket;

public record VehicleRealtimeEvent(
		String eventId,
		String eventType,
		String vehicleId,
		String commandId,
		String occurredAt,
		Object payload
) {
}
