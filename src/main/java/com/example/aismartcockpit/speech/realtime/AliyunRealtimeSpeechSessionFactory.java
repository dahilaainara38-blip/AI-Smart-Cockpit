package com.example.aismartcockpit.speech.realtime;

import com.example.aismartcockpit.speech.provider.aliyun.AliyunNlsTokenService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;

import java.net.http.HttpClient;
import java.time.Duration;

@Component
@ConditionalOnProperty(
		prefix = "cockpit.speech",
		name = "provider",
		havingValue = "aliyun"
)
public class AliyunRealtimeSpeechSessionFactory {

	private final AliyunNlsTokenService tokenService;
	private final ObjectMapper objectMapper;
	private final String appKey;
	private final String gatewayUrl;
	private final int maxSentenceSilenceMillis;
	private final HttpClient httpClient;

	@Autowired
	public AliyunRealtimeSpeechSessionFactory(
			AliyunNlsTokenService tokenService,
			ObjectMapper objectMapper,
			@Value("${cockpit.speech.aliyun.app-key:}") String appKey,
			@Value(
					"${cockpit.speech.aliyun.gateway-url:"
							+ "https://nls-gateway-cn-shanghai.aliyuncs.com}"
			) String gatewayUrl,
			@Value("${cockpit.speech.realtime.max-sentence-silence:800}")
			int maxSentenceSilenceMillis
	) {
		this(
				tokenService,
				objectMapper,
				appKey,
				gatewayUrl,
				maxSentenceSilenceMillis,
				HttpClient.newBuilder()
						.connectTimeout(Duration.ofSeconds(8))
						.build()
		);
	}

	AliyunRealtimeSpeechSessionFactory(
			AliyunNlsTokenService tokenService,
			ObjectMapper objectMapper,
			String appKey,
			String gatewayUrl,
			int maxSentenceSilenceMillis,
			HttpClient httpClient
	) {
		if (appKey == null || appKey.isBlank()) {
			throw new IllegalStateException(
					"ALIYUN_NLS_APP_KEY is required for realtime speech"
			);
		}
		if (maxSentenceSilenceMillis < 200
				|| maxSentenceSilenceMillis > 2000) {
			throw new IllegalStateException(
					"realtime max sentence silence must be between 200 and 2000ms"
			);
		}
		this.tokenService = tokenService;
		this.objectMapper = objectMapper;
		this.appKey = appKey;
		this.gatewayUrl = gatewayUrl;
		this.maxSentenceSilenceMillis = maxSentenceSilenceMillis;
		this.httpClient = httpClient;
	}

	public AliyunRealtimeSpeechSession create(WebSocketSession clientSession) {
		return new AliyunRealtimeSpeechSession(
				clientSession,
				tokenService,
				objectMapper,
				appKey,
				gatewayUrl,
				maxSentenceSilenceMillis,
				httpClient
		);
	}
}
