package com.example.aismartcockpit.websocket;

import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class VehicleWebSocketConfig implements WebSocketConfigurer {

	private final VehicleWebSocketHandler handler;
	private final String[] allowedOriginPatterns;

	public VehicleWebSocketConfig(
			VehicleWebSocketHandler handler,
			@Value(
					"${cockpit.websocket.allowed-origin-patterns:"
							+ "http://localhost:*,http://127.0.0.1:*}"
			) String[] allowedOriginPatterns
	) {
		this.handler = handler;
		this.allowedOriginPatterns = allowedOriginPatterns;
	}

	@Override
	public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
		registry.addHandler(handler, "/ws/v1/vehicles/*")
				.setAllowedOriginPatterns(allowedOriginPatterns);
	}
}
