package com.example.aismartcockpit.speech.realtime;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;

import java.util.concurrent.ConcurrentHashMap;

@Component
@ConditionalOnProperty(
		prefix = "cockpit.speech",
		name = "provider",
		havingValue = "aliyun"
)
public class SpeechRealtimeWebSocketHandler extends AbstractWebSocketHandler {

	private final AliyunRealtimeSpeechSessionFactory sessionFactory;
	private final ConcurrentHashMap<String, AliyunRealtimeSpeechSession> sessions =
			new ConcurrentHashMap<>();

	public SpeechRealtimeWebSocketHandler(
			AliyunRealtimeSpeechSessionFactory sessionFactory
	) {
		this.sessionFactory = sessionFactory;
	}

	@Override
	public void afterConnectionEstablished(WebSocketSession session) {
		AliyunRealtimeSpeechSession realtimeSession =
				sessionFactory.create(session);
		sessions.put(session.getId(), realtimeSession);
		realtimeSession.start();
	}

	@Override
	protected void handleTextMessage(
			WebSocketSession session,
			TextMessage message
	) {
		AliyunRealtimeSpeechSession realtimeSession =
				sessions.get(session.getId());
		if (realtimeSession != null
				&& "STOP".equalsIgnoreCase(message.getPayload())) {
			realtimeSession.stop();
		}
	}

	@Override
	protected void handleBinaryMessage(
			WebSocketSession session,
			BinaryMessage message
	) {
		AliyunRealtimeSpeechSession realtimeSession =
				sessions.get(session.getId());
		if (realtimeSession == null) {
			return;
		}
		byte[] bytes = new byte[message.getPayloadLength()];
		message.getPayload().get(bytes);
		realtimeSession.sendAudio(bytes);
	}

	@Override
	public void afterConnectionClosed(
			WebSocketSession session,
			CloseStatus status
	) {
		AliyunRealtimeSpeechSession realtimeSession =
				sessions.remove(session.getId());
		if (realtimeSession != null) {
			realtimeSession.close();
		}
	}

	@Override
	public void handleTransportError(
			WebSocketSession session,
			Throwable exception
	) {
		AliyunRealtimeSpeechSession realtimeSession =
				sessions.remove(session.getId());
		if (realtimeSession != null) {
			realtimeSession.close();
		}
	}
}
