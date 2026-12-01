package com.example.aismartcockpit.websocket;

import com.example.aismartcockpit.command.model.CommandExecutionResult;
import com.example.aismartcockpit.command.model.CommandType;
import com.example.aismartcockpit.command.model.CreateVehicleCommandRequest;
import com.example.aismartcockpit.vehicle.service.VehicleControlService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.SqlConfig;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Sql(
		scripts = "/test-data-reset.sql",
		config = @SqlConfig(transactionMode = SqlConfig.TransactionMode.ISOLATED)
)
class VehicleWebSocketIntegrationTests {

	@LocalServerPort
	private int port;

	@Autowired
	private VehicleControlService vehicleControlService;

	@Autowired
	private ObjectMapper objectMapper;

	@Test
	void successfulCommandBroadcastsCommandAndVehicleState() throws Exception {
		BlockingQueue<String> messages = new LinkedBlockingQueue<>();
		WebSocketSession session = connect(messages);

		try {
			CommandExecutionResult command = vehicleControlService.executeCommand(
					"CAR-001",
					new CreateVehicleCommandRequest(
							CommandType.SET_CLIMATE_TEMPERATURE,
							objectMapper.readTree("{\"temperature\":23}")
					),
					"websocket-test-user",
					"websocket-state-update"
			);

			JsonNode commandEvent = nextEvent(messages, "COMMAND_STATUS_CHANGED");
			JsonNode stateEvent = nextEvent(messages, "DEVICE_STATE_CHANGED");

			assertThat(commandEvent.get("commandId").asString())
					.isEqualTo(command.commandId());
			assertThat(commandEvent.get("payload").get("status").asString())
					.isEqualTo("SUCCEEDED");
			assertThat(stateEvent.get("vehicleId").asString()).isEqualTo("CAR-001");
			assertThat(stateEvent.get("payload").get("stateVersion").asLong())
					.isEqualTo(2);
			assertThat(stateEvent.get("payload")
					.get("state")
					.get("climate")
					.get("temperature")
					.asInt()).isEqualTo(23);
		}
		finally {
			session.close();
		}
	}

	@Test
	void idempotentReplayDoesNotBroadcastAgain() throws Exception {
		BlockingQueue<String> messages = new LinkedBlockingQueue<>();
		WebSocketSession session = connect(messages);
		CreateVehicleCommandRequest request = new CreateVehicleCommandRequest(
				CommandType.SET_CLIMATE_TEMPERATURE,
				objectMapper.readTree("{\"temperature\":25}")
		);

		try {
			vehicleControlService.executeCommand(
					"CAR-001",
					request,
					"websocket-test-user",
					"websocket-idempotent-replay"
			);
			nextEvent(messages, "COMMAND_STATUS_CHANGED");
			nextEvent(messages, "DEVICE_STATE_CHANGED");

			vehicleControlService.executeCommand(
					"CAR-001",
					request,
					"websocket-test-user",
					"websocket-idempotent-replay"
			);

			assertThat(messages.poll(500, TimeUnit.MILLISECONDS)).isNull();
		}
		finally {
			session.close();
		}
	}

	private WebSocketSession connect(BlockingQueue<String> messages)
			throws Exception {
		StandardWebSocketClient client = new StandardWebSocketClient();
		return client.execute(
				new TextWebSocketHandler() {
					@Override
					protected void handleTextMessage(
							WebSocketSession session,
							TextMessage message
					) {
						messages.add(message.getPayload());
					}
				},
				"ws://localhost:" + port + "/ws/v1/vehicles/CAR-001"
		).get(5, TimeUnit.SECONDS);
	}

	private JsonNode nextEvent(
			BlockingQueue<String> messages,
			String eventType
	) throws Exception {
		for (int attempt = 0; attempt < 4; attempt++) {
			String message = messages.poll(5, TimeUnit.SECONDS);
			assertThat(message).as("WebSocket event message").isNotNull();
			JsonNode event = objectMapper.readTree(message);
			if (eventType.equals(event.get("eventType").asString())) {
				return event;
			}
		}
		throw new AssertionError("WebSocket event not received: " + eventType);
	}
}
