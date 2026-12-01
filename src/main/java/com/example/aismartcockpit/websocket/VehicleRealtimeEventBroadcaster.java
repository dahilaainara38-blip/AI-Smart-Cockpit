package com.example.aismartcockpit.websocket;

import com.example.aismartcockpit.command.model.CommandExecutionResult;
import com.example.aismartcockpit.command.model.CommandStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Component
public class VehicleRealtimeEventBroadcaster {

	private final VehicleWebSocketHandler handler;

	public VehicleRealtimeEventBroadcaster(VehicleWebSocketHandler handler) {
		this.handler = handler;
	}

	@TransactionalEventListener(
			phase = TransactionPhase.AFTER_COMMIT,
			fallbackExecution = true
	)
	public void onCommandCompleted(VehicleCommandCompletedEvent event) {
		CommandExecutionResult command = event.command();
		handler.broadcast(
				command.vehicleId(),
				new VehicleRealtimeEvent(
						"EVT-" + UUID.randomUUID(),
						"COMMAND_STATUS_CHANGED",
						command.vehicleId(),
						command.commandId(),
						Instant.now().toString(),
						Map.of(
								"commandType", command.commandType().name(),
								"status", command.status().name(),
								"message", command.message()
						)
				)
		);

		if (command.status() == CommandStatus.SUCCEEDED && command.state() != null) {
			handler.broadcast(
					command.vehicleId(),
					new VehicleRealtimeEvent(
							"EVT-" + UUID.randomUUID(),
							"DEVICE_STATE_CHANGED",
							command.vehicleId(),
							command.commandId(),
							Instant.now().toString(),
							Map.of(
									"state", command.state(),
									"stateVersion", command.stateVersion()
							)
					)
			);
		}
	}
}
