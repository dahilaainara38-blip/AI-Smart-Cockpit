package com.example.aismartcockpit.speech.provider.aliyun;

import com.example.aismartcockpit.common.error.BusinessException;
import com.example.aismartcockpit.speech.model.SpeechSynthesisResponse;
import com.example.aismartcockpit.speech.model.SpeechTranscriptionResponse;
import com.example.aismartcockpit.speech.provider.SpeechProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Component
@ConditionalOnProperty(
		prefix = "cockpit.speech",
		name = "provider",
		havingValue = "aliyun"
)
public class AliyunSpeechProvider implements SpeechProvider {

	private static final int MAX_TTS_CHARACTERS_PER_REQUEST = 300;
	private static final Set<Character> SENTENCE_DELIMITERS = Set.of(
			'。',
			'！',
			'？',
			'；',
			'.',
			'!',
			'?',
			';',
			'，',
			','
	);

	private final AliyunNlsTokenService tokenService;
	private final ObjectMapper objectMapper;
	private final String appKey;
	private final String gatewayUrl;
	private final String ttsVoice;
	private final String ttsFormat;
	private final int sampleRate;
	private final int volume;
	private final int speechRate;
	private final int pitchRate;
	private final HttpClient httpClient;

	@Autowired
	public AliyunSpeechProvider(
			AliyunNlsTokenService tokenService,
			ObjectMapper objectMapper,
			@Value("${cockpit.speech.aliyun.app-key:}") String appKey,
			@Value(
					"${cockpit.speech.aliyun.gateway-url:"
							+ "https://nls-gateway-cn-shanghai.aliyuncs.com}"
			) String gatewayUrl,
			@Value("${cockpit.speech.aliyun.tts-voice:siqi}")
			String ttsVoice,
			@Value("${cockpit.speech.aliyun.tts-format:mp3}")
			String ttsFormat,
			@Value("${cockpit.speech.aliyun.sample-rate:24000}")
			int sampleRate,
			@Value("${cockpit.speech.aliyun.tts-volume:55}")
			int volume,
			@Value("${cockpit.speech.aliyun.speech-rate:-80}")
			int speechRate,
			@Value("${cockpit.speech.aliyun.pitch-rate:-20}")
			int pitchRate
	) {
		this(
				tokenService,
				objectMapper,
				appKey,
				gatewayUrl,
				ttsVoice,
				ttsFormat,
				sampleRate,
				volume,
				speechRate,
				pitchRate,
				HttpClient.newBuilder()
						.connectTimeout(Duration.ofSeconds(5))
						.build()
		);
	}

	AliyunSpeechProvider(
			AliyunNlsTokenService tokenService,
			ObjectMapper objectMapper,
			String appKey,
			String gatewayUrl,
			String ttsVoice,
			String ttsFormat,
			int sampleRate,
			int volume,
			int speechRate,
			int pitchRate,
			HttpClient httpClient
	) {
		if (appKey == null || appKey.isBlank()) {
			throw new IllegalStateException(
					"ALIYUN_NLS_APP_KEY is required when SPEECH_PROVIDER=aliyun"
			);
		}
		if (!Set.of("mp3", "wav").contains(ttsFormat)) {
			throw new IllegalStateException(
					"ALIYUN_TTS_FORMAT must be mp3 or wav"
			);
		}
		if (volume < 0 || volume > 100) {
			throw new IllegalStateException("ALIYUN_TTS_VOLUME must be 0 to 100");
		}
		if (speechRate < -500 || speechRate > 500) {
			throw new IllegalStateException(
					"ALIYUN_TTS_SPEECH_RATE must be -500 to 500"
			);
		}
		if (pitchRate < -500 || pitchRate > 500) {
			throw new IllegalStateException(
					"ALIYUN_TTS_PITCH_RATE must be -500 to 500"
			);
		}
		this.tokenService = tokenService;
		this.objectMapper = objectMapper;
		this.appKey = appKey;
		this.gatewayUrl = gatewayUrl.endsWith("/")
				? gatewayUrl.substring(0, gatewayUrl.length() - 1)
				: gatewayUrl;
		this.ttsVoice = ttsVoice;
		this.ttsFormat = ttsFormat;
		this.sampleRate = sampleRate;
		this.volume = volume;
		this.speechRate = speechRate;
		this.pitchRate = pitchRate;
		this.httpClient = httpClient;
	}

	@Override
	public SpeechTranscriptionResponse transcribe(
			MultipartFile audio,
			String demoTranscript
	) {
		byte[] audioBytes;
		try {
			audioBytes = audio.getBytes();
		}
		catch (IOException exception) {
			throw speechError(
					"AUDIO_READ_ERROR",
					"could not read uploaded audio",
					HttpStatus.BAD_REQUEST
			);
		}

		HttpRequest request = HttpRequest.newBuilder(
						URI.create(
								gatewayUrl
										+ "/stream/v1/asr?appkey="
										+ AliyunNlsTokenService.percentEncode(appKey)
										+ "&format=wav&sample_rate=16000"
										+ "&enable_punctuation_prediction=true"
										+ "&enable_inverse_text_normalization=true"
						)
				)
				.timeout(Duration.ofSeconds(30))
				.header("X-NLS-Token", tokenService.accessToken())
				.header("Content-Type", "application/octet-stream")
				.POST(HttpRequest.BodyPublishers.ofByteArray(audioBytes))
				.build();

		HttpResponse<String> response = send(
				request,
				HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
		);
		JsonNode body = readJson(response.body(), "Aliyun ASR");
		int status = body.path("status").asInt(-1);
		if (response.statusCode() < 200 || response.statusCode() >= 300
				|| status != 20000000) {
			throw providerError(
					"ALIYUN_ASR_ERROR",
					"Aliyun ASR failed",
					response.statusCode(),
					body
			);
		}
		String transcript = body.path("result").asString("").trim();
		String taskId = body.path("task_id").asString("ASR-" + UUID.randomUUID());
		return new SpeechTranscriptionResponse(
				taskId,
				"ALIYUN",
				"COMPLETED",
				transcript,
				null,
				audio.getSize()
		);
	}

	@Override
	public SpeechSynthesisResponse synthesize(String text) {
		List<String> segments = splitText(text);
		byte[] audio = new byte[0];
		String requestId = null;
		for (String segment : segments) {
			SynthesizedPart part = synthesizePart(segment);
			audio = concatenate(audio, part.audio());
			if (requestId == null) {
				requestId = part.requestId();
			}
		}
		String mimeType = "wav".equals(ttsFormat) ? "audio/wav" : "audio/mpeg";
		return new SpeechSynthesisResponse(
				requestId == null ? "TTS-" + UUID.randomUUID() : requestId,
				"ALIYUN",
				"COMPLETED",
				text,
				mimeType,
				null,
				Base64.getEncoder().encodeToString(audio)
		);
	}

	private SynthesizedPart synthesizePart(String text) {
		ObjectNode body = objectMapper.createObjectNode();
		body.put("appkey", appKey);
		body.put("text", text);
		body.put("format", ttsFormat);
		body.put("voice", ttsVoice);
		body.put("sample_rate", sampleRate);
		body.put("volume", volume);
		body.put("speech_rate", speechRate);
		body.put("pitch_rate", pitchRate);

		HttpRequest request = HttpRequest.newBuilder(
						URI.create(gatewayUrl + "/stream/v1/tts")
				)
				.timeout(Duration.ofSeconds(45))
				.header("X-NLS-Token", tokenService.accessToken())
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(
						body.toString(),
						StandardCharsets.UTF_8
				))
				.build();

		HttpResponse<byte[]> response = send(
				request,
				HttpResponse.BodyHandlers.ofByteArray()
		);
		String contentType = response.headers()
				.firstValue("Content-Type")
				.orElse("");
		if (response.statusCode() < 200 || response.statusCode() >= 300
				|| !contentType.startsWith("audio/")) {
			JsonNode error = tryReadJson(response.body());
			throw providerError(
					"ALIYUN_TTS_ERROR",
					"Aliyun TTS failed",
					response.statusCode(),
					error
			);
		}
		String requestId = response.headers()
				.firstValue("X-NLS-RequestId")
				.orElse("TTS-" + UUID.randomUUID());
		return new SynthesizedPart(requestId, response.body());
	}

	private List<String> splitText(String text) {
		List<String> segments = new ArrayList<>();
		int start = 0;
		while (start < text.length()) {
			int remaining = text.length() - start;
			if (remaining <= MAX_TTS_CHARACTERS_PER_REQUEST) {
				segments.add(text.substring(start));
				break;
			}
			int preferredEnd = start + MAX_TTS_CHARACTERS_PER_REQUEST - 20;
			int end = start + MAX_TTS_CHARACTERS_PER_REQUEST;
			for (int index = end - 1; index >= preferredEnd; index--) {
				if (SENTENCE_DELIMITERS.contains(text.charAt(index))) {
					end = index + 1;
					break;
				}
			}
			segments.add(text.substring(start, end));
			start = end;
		}
		return segments;
	}

	private <T> HttpResponse<T> send(
			HttpRequest request,
			HttpResponse.BodyHandler<T> bodyHandler
	) {
		try {
			return httpClient.send(request, bodyHandler);
		}
		catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
			throw speechError(
					"ALIYUN_REQUEST_INTERRUPTED",
					"Aliyun speech request was interrupted",
					HttpStatus.BAD_GATEWAY
			);
		}
		catch (IOException exception) {
			throw speechError(
					"ALIYUN_CONNECTION_ERROR",
					"Aliyun speech request failed: "
							+ exception.getClass().getSimpleName(),
					HttpStatus.BAD_GATEWAY
			);
		}
	}

	private JsonNode readJson(String body, String operation) {
		try {
			return objectMapper.readTree(body);
		}
		catch (JacksonException exception) {
			throw speechError(
					"ALIYUN_INVALID_RESPONSE",
					operation + " returned invalid JSON",
					HttpStatus.BAD_GATEWAY
			);
		}
	}

	private JsonNode tryReadJson(byte[] body) {
		try {
			return objectMapper.readTree(body);
		}
		catch (JacksonException exception) {
			return objectMapper.createObjectNode();
		}
	}

	private BusinessException providerError(
			String code,
			String prefix,
			int httpStatus,
			JsonNode body
	) {
		String message = body == null
				? "unknown error"
				: body.path("message").asString(
						body.path("Message").asString("unknown error")
				);
		return speechError(
				code,
				prefix + " (HTTP " + httpStatus + "): " + message,
				HttpStatus.BAD_GATEWAY
		);
	}

	private BusinessException speechError(
			String code,
			String message,
			HttpStatus status
	) {
		return new BusinessException(code, message, status);
	}

	private byte[] concatenate(byte[] first, byte[] second) {
		byte[] combined = new byte[first.length + second.length];
		System.arraycopy(first, 0, combined, 0, first.length);
		System.arraycopy(second, 0, combined, first.length, second.length);
		return combined;
	}

	private record SynthesizedPart(String requestId, byte[] audio) {
	}
}
