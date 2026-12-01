package com.example.aismartcockpit.websocket;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

@Component
public class VehicleWebSocketHandler extends TextWebSocketHandler {

	private static final Logger log = LoggerFactory.getLogger(
			VehicleWebSocketHandler.class
	);
	private static final String VEHICLE_ID_ATTRIBUTE = "vehicleId";
	private static final String PATH_PREFIX = "/ws/v1/vehicles/";

	private final ObjectMapper objectMapper;
	private final ConcurrentHashMap<String, Set<WebSocketSession>> sessions =
			new ConcurrentHashMap<>();

	public VehicleWebSocketHandler(ObjectMapper objectMapper) {
		this.objectMapper = objectMapper;
	}

	@Override
	public void afterConnectionEstablished(WebSocketSession session) throws Exception {
		String vehicleId = vehicleId(session);
		session.getAttributes().put(VEHICLE_ID_ATTRIBUTE, vehicleId);
		sessions.computeIfAbsent(
				vehicleId,
				ignored -> new CopyOnWriteArraySet<>()
		).add(session);
	}

	@Override
	public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
		String vehicleId = (String) session.getAttributes().get(VEHICLE_ID_ATTRIBUTE);
		if (vehicleId == null) {
			return;
		}
		Set<WebSocketSession> vehicleSessions = sessions.get(vehicleId);
		if (vehicleSessions == null) {
			return;
		}
		vehicleSessions.remove(session);
		if (vehicleSessions.isEmpty()) {
			sessions.remove(vehicleId, vehicleSessions);
		}
	}

	public void broadcast(String vehicleId, VehicleRealtimeEvent event) {
		Set<WebSocketSession> vehicleSessions = sessions.get(vehicleId);
		if (vehicleSessions == null || vehicleSessions.isEmpty()) {
			return;
		}

		String payload;
		try {
			payload = objectMapper.writeValueAsString(event);
		}
		catch (RuntimeException exception) {
			log.error("Failed to serialize vehicle WebSocket event", exception);
			return;
		}
		for (WebSocketSession session : vehicleSessions) {
			if (!session.isOpen()) {
				vehicleSessions.remove(session);
				continue;
			}
			try {
				synchronized (session) {
					session.sendMessage(new TextMessage(payload));
				}
			}
			catch (IOException exception) {
				log.warn("Failed to send vehicle WebSocket event", exception);
				vehicleSessions.remove(session);
			}
		}
	}

	private String vehicleId(WebSocketSession session) {
		if (session.getUri() == null) {
			throw new IllegalArgumentException("WebSocket URI is missing");
		}
		String path = session.getUri().getPath();
		if (!path.startsWith(PATH_PREFIX) || path.length() == PATH_PREFIX.length()) {
			throw new IllegalArgumentException("Invalid vehicle WebSocket path");
		}
		return path.substring(PATH_PREFIX.length());
	}
}
