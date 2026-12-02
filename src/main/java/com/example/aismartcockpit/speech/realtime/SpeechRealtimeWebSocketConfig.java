package com.example.aismartcockpit.speech.realtime;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@ConditionalOnProperty(
		prefix = "cockpit.speech",
		name = "provider",
		havingValue = "aliyun"
)
public class SpeechRealtimeWebSocketConfig implements WebSocketConfigurer {

	private final SpeechRealtimeWebSocketHandler handler;
	private final String[] allowedOriginPatterns;

	public SpeechRealtimeWebSocketConfig(
			SpeechRealtimeWebSocketHandler handler,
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
		registry.addHandler(handler, "/ws/v1/speech/realtime")
				.setAllowedOriginPatterns(allowedOriginPatterns);
	}
}
