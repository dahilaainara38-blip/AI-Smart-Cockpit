package com.example.aismartcockpit.speech.provider.aliyun;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AliyunSpeechProviderTests {

	private HttpServer server;
	private String baseUrl;
	private final ObjectMapper objectMapper = new ObjectMapper();

	@BeforeEach
	void startServer() throws IOException {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
	}

	@AfterEach
	void stopServer() {
		server.stop(0);
	}

	@Test
	void tokenIsSignedAndCachedUntilExpiry() throws Exception {
		AtomicInteger requests = new AtomicInteger();
		AtomicReference<String> query = new AtomicReference<>();
		server.createContext("/", exchange -> {
			requests.incrementAndGet();
			query.set(exchange.getRequestURI().getRawQuery());
			respondJson(exchange, """
					{
					  "Token": {
					    "Id": "test-nls-token",
					    "ExpireTime": %d
					  }
					}
					""".formatted(Instant.now().getEpochSecond() + 3_600));
		});
		server.start();

		AliyunNlsTokenService tokenService = new AliyunNlsTokenService(
				objectMapper,
				"test-access-key-id",
				"test-access-key-secret",
				"cn-shanghai",
				baseUrl + "/",
				HttpClient.newHttpClient()
		);

		assertThat(tokenService.accessToken()).isEqualTo("test-nls-token");
		assertThat(tokenService.accessToken()).isEqualTo("test-nls-token");
		assertThat(requests).hasValue(1);
		assertThat(query.get())
				.contains("AccessKeyId=test-access-key-id")
				.contains("Action=CreateToken")
				.contains("Signature=")
				.contains("Version=2019-02-28");
	}

	@Test
	void providerCallsAliyunAsrAndTtsContracts() throws Exception {
		AliyunNlsTokenService tokenService = mock(AliyunNlsTokenService.class);
		when(tokenService.accessToken()).thenReturn("test-nls-token");

		AtomicReference<String> asrToken = new AtomicReference<>();
		AtomicReference<String> asrQuery = new AtomicReference<>();
		server.createContext("/stream/v1/asr", exchange -> {
			asrToken.set(exchange.getRequestHeaders().getFirst("X-NLS-Token"));
			asrQuery.set(exchange.getRequestURI().getRawQuery());
			respondJson(exchange, """
					{
					  "task_id": "asr-task-1",
					  "result": "把空调调到23度",
					  "status": 20000000,
					  "message": "SUCCESS"
					}
					""");
		});

		byte[] synthesizedBytes = new byte[] {1, 3, 5, 7};
		server.createContext("/stream/v1/tts", exchange -> {
			assertThat(exchange.getRequestHeaders().getFirst("X-NLS-Token"))
					.isEqualTo("test-nls-token");
			String requestBody = new String(
					exchange.getRequestBody().readAllBytes(),
					StandardCharsets.UTF_8
			);
			assertThat(requestBody)
					.contains("\"appkey\":\"test-app-key\"")
					.contains("\"format\":\"mp3\"")
					.contains("\"voice\":\"siqi\"")
					.contains("\"sample_rate\":24000")
					.contains("\"volume\":55")
					.contains("\"speech_rate\":-80")
					.contains("\"pitch_rate\":-20");
			exchange.getResponseHeaders().add("Content-Type", "audio/mpeg");
			exchange.getResponseHeaders().add("X-NLS-RequestId", "tts-request-1");
			exchange.sendResponseHeaders(200, synthesizedBytes.length);
			exchange.getResponseBody().write(synthesizedBytes);
			exchange.close();
		});
		server.start();

		AliyunSpeechProvider provider = new AliyunSpeechProvider(
				tokenService,
				objectMapper,
				"test-app-key",
				baseUrl,
				"siqi",
				"mp3",
				24000,
				55,
				-80,
				-20,
				HttpClient.newHttpClient()
		);

		var transcription = provider.transcribe(
				new MockMultipartFile(
						"audio",
						"voice.wav",
						"audio/wav",
						new byte[] {1, 2, 3}
				),
				null
		);
		var synthesis = provider.synthesize("空调已调好");

		assertThat(asrToken.get()).isEqualTo("test-nls-token");
		assertThat(asrQuery.get())
				.contains("appkey=test-app-key")
				.contains("format=wav")
				.contains("sample_rate=16000");
		assertThat(transcription.provider()).isEqualTo("ALIYUN");
		assertThat(transcription.requestId()).isEqualTo("asr-task-1");
		assertThat(transcription.transcript()).isEqualTo("把空调调到23度");
		assertThat(transcription.confidence()).isNull();
		assertThat(synthesis.provider()).isEqualTo("ALIYUN");
		assertThat(synthesis.requestId()).isEqualTo("tts-request-1");
		assertThat(synthesis.format()).isEqualTo("audio/mpeg");
		assertThat(Base64.getDecoder().decode(synthesis.audioBase64()))
				.containsExactly(synthesizedBytes);
	}

	private void respondJson(HttpExchange exchange, String body) throws IOException {
		byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
		exchange.getResponseHeaders().add("Content-Type", "application/json");
		exchange.sendResponseHeaders(200, bytes.length);
		exchange.getResponseBody().write(bytes);
		exchange.close();
	}
}
