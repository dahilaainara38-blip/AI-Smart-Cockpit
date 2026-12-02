package com.example.aismartcockpit.speech.realtime;

import com.example.aismartcockpit.speech.provider.aliyun.AliyunNlsTokenService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public class AliyunRealtimeSpeechSession {

	private static final Logger log = LoggerFactory.getLogger(
			AliyunRealtimeSpeechSession.class
	);
	private static final String NAMESPACE = "SpeechTranscriber";

	private final WebSocketSession clientSession;
	private final AliyunNlsTokenService tokenService;
	private final ObjectMapper objectMapper;
	private final String appKey;
	private final String gatewayUrl;
	private final int maxSentenceSilenceMillis;
	private final HttpClient httpClient;
	private final String taskId = randomHexId();
	private final StringBuilder inboundText = new StringBuilder();
	private final List<String> completedSentences = new ArrayList<>();
	private final AtomicBoolean ready = new AtomicBoolean();
	private final AtomicBoolean stopped = new AtomicBoolean();
	private final AtomicBoolean closed = new AtomicBoolean();
	private volatile WebSocket aliyunSocket;

	public AliyunRealtimeSpeechSession(
			WebSocketSession clientSession,
			AliyunNlsTokenService tokenService,
			ObjectMapper objectMapper,
			String appKey,
			String gatewayUrl,
			int maxSentenceSilenceMillis,
			HttpClient httpClient
	) {
		this.clientSession = clientSession;
		this.tokenService = tokenService;
		this.objectMapper = objectMapper;
		this.appKey = appKey;
		String normalizedGateway = gatewayUrl.endsWith("/")
				? gatewayUrl.substring(0, gatewayUrl.length() - 1)
				: gatewayUrl;
		this.gatewayUrl = normalizedGateway
				.replaceFirst("^https://", "wss://")
				.replaceFirst("^http://", "ws://");
		this.maxSentenceSilenceMillis = maxSentenceSilenceMillis;
		this.httpClient = httpClient;
	}

	public void start() {
		try {
			String token = tokenService.accessToken();
			URI uri = URI.create(
					gatewayUrl
							+ "/ws/v1?token="
							+ AliyunNlsTokenService.percentEncode(token)
			);
			httpClient.newWebSocketBuilder()
					.connectTimeout(Duration.ofSeconds(8))
					.buildAsync(uri, new AliyunListener())
					.whenComplete((socket, error) -> {
						if (error != null) {
							logConnectionFailure(error);
							fail("实时语音连接失败");
							return;
						}
						if (closed.get()) {
							socket.sendClose(
									WebSocket.NORMAL_CLOSURE,
									"client closed"
							);
							return;
						}
						aliyunSocket = socket;
						sendStartTranscription();
					});
		}
		catch (RuntimeException exception) {
			fail("实时语音初始化失败");
		}
	}

	public void sendAudio(byte[] audio) {
		WebSocket socket = aliyunSocket;
		if (!ready.get() || socket == null || socket.isOutputClosed()) {
			return;
		}
		socket.sendBinary(ByteBuffer.wrap(audio), true)
				.exceptionally(error -> {
					fail("音频流发送失败");
					return null;
				});
	}

	public void stop() {
		if (!stopped.compareAndSet(false, true)) {
			return;
		}
		ready.set(false);
		sendCommand("StopTranscription", null);
		CompletableFutureSupport.delay(
				() -> fail("实时识别超时"),
				6,
				TimeUnit.SECONDS
		);
	}

	public void close() {
		if (!closed.compareAndSet(false, true)) {
			return;
		}
		ready.set(false);
		WebSocket socket = aliyunSocket;
		aliyunSocket = null;
		if (socket != null && !socket.isOutputClosed()) {
			socket.sendClose(WebSocket.NORMAL_CLOSURE, "closed");
		}
		closeClient();
	}

	private void sendStartTranscription() {
		ObjectNode payload = objectMapper.createObjectNode();
		payload.put("format", "pcm");
		payload.put("sample_rate", 16000);
		payload.put("enable_intermediate_result", true);
		payload.put("enable_punctuation_prediction", true);
		payload.put("enable_inverse_text_normalization", true);
		payload.put("max_sentence_silence", maxSentenceSilenceMillis);
		sendCommand("StartTranscription", payload);
	}

	private void sendCommand(String name, ObjectNode payload) {
		WebSocket socket = aliyunSocket;
		if (socket == null || socket.isOutputClosed()) {
			fail("实时语音连接不可用");
			return;
		}
		ObjectNode message = objectMapper.createObjectNode();
		ObjectNode header = message.putObject("header");
		header.put("message_id", randomHexId());
		header.put("task_id", taskId);
		header.put("namespace", NAMESPACE);
		header.put("name", name);
		header.put("appkey", appKey);
		if (payload != null) {
			message.set("payload", payload);
		}
		socket.sendText(message.toString(), true)
				.exceptionally(error -> {
					fail("实时语音指令发送失败");
					return null;
				});
	}

	private void onAliyunMessage(String json) {
		try {
			JsonNode message = objectMapper.readTree(json);
			JsonNode header = message.path("header");
			JsonNode payload = message.path("payload");
			String name = header.path("name").asString("");
			int status = header.path("status").asInt(20000000);
			if (status != 20000000) {
				String statusText = header.path("status_text").asString(
						"unknown Aliyun speech error"
				);
				fail(statusText);
				return;
			}

			switch (name) {
				case "TranscriptionStarted" -> {
					ready.set(true);
					sendClient(RealtimeSpeechEvent.ready(taskId));
				}
				case "TranscriptionResultChanged" -> sendClient(
						RealtimeSpeechEvent.partial(
								taskId,
								payload.path("result").asString(""),
								payload.path("index").asInt(1)
						)
				);
				case "SentenceEnd" -> {
					String text = payload.path("result").asString("").trim();
					if (!text.isEmpty()) {
						completedSentences.add(text);
					}
					sendClient(
							RealtimeSpeechEvent.sentence(
									taskId,
									text,
									payload.has("confidence")
											? payload.path("confidence").asDouble()
											: null,
									payload.path("index").asInt(1)
							)
					);
				}
				case "TranscriptionCompleted" -> complete();
				case "TaskFailed" -> fail(
						header.path("status_text").asString(
								"实时语音识别失败"
						)
				);
				default -> {
					// Other protocol events do not affect the UI state.
				}
			}
		}
		catch (RuntimeException exception) {
			fail("实时语音响应格式错误");
		}
	}

	private void complete() {
		if (!closed.compareAndSet(false, true)) {
			return;
		}
		ready.set(false);
		sendClient(
				RealtimeSpeechEvent.completed(
						taskId,
						String.join("", completedSentences)
				)
		);
		WebSocket socket = aliyunSocket;
		aliyunSocket = null;
		if (socket != null && !socket.isOutputClosed()) {
			socket.sendClose(WebSocket.NORMAL_CLOSURE, "completed");
		}
		closeClient();
	}

	private void fail(String message) {
		if (!closed.compareAndSet(false, true)) {
			return;
		}
		ready.set(false);
		sendClient(RealtimeSpeechEvent.error(message));
		WebSocket socket = aliyunSocket;
		aliyunSocket = null;
		if (socket != null && !socket.isOutputClosed()) {
			socket.abort();
		}
		closeClient();
	}

	private void sendClient(RealtimeSpeechEvent event) {
		if (!clientSession.isOpen()) {
			return;
		}
		try {
			String json = objectMapper.writeValueAsString(event);
			synchronized (clientSession) {
				clientSession.sendMessage(new TextMessage(json));
			}
		}
		catch (Exception exception) {
			log.debug("Unable to send realtime speech event to browser");
		}
	}

	private void closeClient() {
		if (!clientSession.isOpen()) {
			return;
		}
		try {
			clientSession.close(CloseStatus.NORMAL);
		}
		catch (Exception exception) {
			log.debug("Unable to close realtime speech browser session");
		}
	}

	private static String randomHexId() {
		return java.util.UUID.randomUUID()
				.toString()
				.replace("-", "");
	}

	private final class AliyunListener implements WebSocket.Listener {

		@Override
		public void onOpen(WebSocket webSocket) {
			webSocket.request(1);
		}

		@Override
		public CompletionStage<?> onText(
				WebSocket webSocket,
				CharSequence data,
				boolean last
		) {
			inboundText.append(data);
			if (last) {
				String message = inboundText.toString();
				inboundText.setLength(0);
				onAliyunMessage(message);
			}
			webSocket.request(1);
			return null;
		}

		@Override
		public CompletionStage<?> onClose(
				WebSocket webSocket,
				int statusCode,
				String reason
		) {
			if (!closed.get()) {
				fail("实时语音连接已关闭");
			}
			return null;
		}

		@Override
		public void onError(WebSocket webSocket, Throwable error) {
			logConnectionFailure(error);
			fail("实时语音连接异常");
		}
	}

	private void logConnectionFailure(Throwable error) {
		Throwable cause = error;
		while (cause != null
				&& !(cause instanceof WebSocketHandshakeException)
				&& cause.getCause() != null) {
			cause = cause.getCause();
		}
		if (cause instanceof WebSocketHandshakeException handshake) {
			log.warn(
					"Aliyun realtime WebSocket handshake failed with HTTP {}",
					handshake.getResponse().statusCode()
			);
			return;
		}
		log.warn(
				"Aliyun realtime WebSocket failed with {}",
				cause == null ? "unknown error" : cause.getClass().getSimpleName()
		);
	}

	private static final class CompletableFutureSupport {

		private CompletableFutureSupport() {
		}

		static void delay(Runnable action, long delay, TimeUnit unit) {
			java.util.concurrent.CompletableFuture.delayedExecutor(delay, unit)
					.execute(action);
		}
	}
}
