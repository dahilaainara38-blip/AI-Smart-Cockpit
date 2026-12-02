package com.example.aismartcockpit.speech.provider.aliyun;

import com.example.aismartcockpit.common.error.BusinessException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

@Service
@ConditionalOnProperty(
		prefix = "cockpit.speech",
		name = "provider",
		havingValue = "aliyun"
)
public class AliyunNlsTokenService {

	private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);
	private static final long TOKEN_REFRESH_MARGIN_SECONDS = 60;

	private final ObjectMapper objectMapper;
	private final String accessKeyId;
	private final String accessKeySecret;
	private final String regionId;
	private final String tokenEndpoint;
	private final HttpClient httpClient;
	private volatile CachedToken cachedToken;

	@Autowired
	public AliyunNlsTokenService(
			ObjectMapper objectMapper,
			@Value("${cockpit.speech.aliyun.access-key-id:}")
			String accessKeyId,
			@Value("${cockpit.speech.aliyun.access-key-secret:}")
			String accessKeySecret,
			@Value("${cockpit.speech.aliyun.region:cn-shanghai}")
			String regionId,
			@Value(
					"${cockpit.speech.aliyun.token-endpoint:"
							+ "https://nls-meta.cn-shanghai.aliyuncs.com/}"
			) String tokenEndpoint
	) {
		this(
				objectMapper,
				accessKeyId,
				accessKeySecret,
				regionId,
				tokenEndpoint,
				HttpClient.newBuilder()
						.connectTimeout(Duration.ofSeconds(5))
						.build()
		);
	}

	AliyunNlsTokenService(
			ObjectMapper objectMapper,
			String accessKeyId,
			String accessKeySecret,
			String regionId,
			String tokenEndpoint,
			HttpClient httpClient
	) {
		if (accessKeyId == null || accessKeyId.isBlank()
				|| accessKeySecret == null || accessKeySecret.isBlank()) {
			throw new IllegalStateException(
					"ALIYUN_ACCESS_KEY_ID and ALIYUN_ACCESS_KEY_SECRET are required "
							+ "when SPEECH_PROVIDER=aliyun"
			);
		}
		this.objectMapper = objectMapper;
		this.accessKeyId = accessKeyId;
		this.accessKeySecret = accessKeySecret;
		this.regionId = regionId;
		this.tokenEndpoint = ensureTrailingSlash(tokenEndpoint);
		this.httpClient = httpClient;
	}

	public String accessToken() {
		CachedToken current = cachedToken;
		if (current != null && Instant.now().isBefore(current.refreshAt())) {
			return current.value();
		}
		synchronized (this) {
			current = cachedToken;
			if (current != null && Instant.now().isBefore(current.refreshAt())) {
				return current.value();
			}
			cachedToken = requestToken();
			return cachedToken.value();
		}
	}

	private CachedToken requestToken() {
		Map<String, String> parameters = new TreeMap<>();
		parameters.put("AccessKeyId", accessKeyId);
		parameters.put("Action", "CreateToken");
		parameters.put("Format", "JSON");
		parameters.put("RegionId", regionId);
		parameters.put("SignatureMethod", "HMAC-SHA1");
		parameters.put("SignatureNonce", UUID.randomUUID().toString());
		parameters.put("SignatureVersion", "1.0");
		parameters.put(
				"Timestamp",
				Instant.now().truncatedTo(ChronoUnit.SECONDS).toString()
		);
		parameters.put("Version", "2019-02-28");

		String canonicalQuery = parameters.entrySet().stream()
				.map(entry -> percentEncode(entry.getKey())
						+ "="
						+ percentEncode(entry.getValue()))
				.reduce((left, right) -> left + "&" + right)
				.orElse("");
		String stringToSign = "GET&%2F&" + percentEncode(canonicalQuery);
		String signature = sign(stringToSign);
		URI uri = URI.create(
				tokenEndpoint
						+ "?"
						+ canonicalQuery
						+ "&Signature="
						+ percentEncode(signature)
		);

		HttpRequest request = HttpRequest.newBuilder(uri)
				.timeout(REQUEST_TIMEOUT)
				.header("Accept", "application/json")
				.GET()
				.build();

		try {
			HttpResponse<String> response = httpClient.send(
					request,
					HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
			);
			if (response.statusCode() < 200 || response.statusCode() >= 300) {
				throw tokenError("Aliyun token endpoint returned HTTP "
						+ response.statusCode());
			}
			JsonNode root = objectMapper.readTree(response.body());
			JsonNode token = root.path("Token");
			String tokenId = token.path("Id").asString("");
			long expireEpochSeconds = token.path("ExpireTime").asLong(0);
			if (tokenId.isBlank() || expireEpochSeconds <= 0) {
				throw tokenError("Aliyun token response did not contain Token.Id "
						+ "or Token.ExpireTime");
			}
			Instant refreshAt = Instant.ofEpochSecond(expireEpochSeconds)
					.minusSeconds(TOKEN_REFRESH_MARGIN_SECONDS);
			return new CachedToken(tokenId, refreshAt);
		}
		catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
			throw tokenError("Aliyun token request was interrupted");
		}
		catch (IOException | JacksonException exception) {
			throw tokenError("Aliyun token request failed: "
					+ exception.getClass().getSimpleName());
		}
	}

	private String sign(String stringToSign) {
		try {
			Mac mac = Mac.getInstance("HmacSHA1");
			mac.init(new SecretKeySpec(
					(accessKeySecret + "&").getBytes(StandardCharsets.UTF_8),
					"HmacSHA1"
			));
			return Base64.getEncoder().encodeToString(
					mac.doFinal(stringToSign.getBytes(StandardCharsets.UTF_8))
			);
		}
		catch (Exception exception) {
			throw new IllegalStateException("could not sign Aliyun token request", exception);
		}
	}

	private BusinessException tokenError(String message) {
		return new BusinessException(
				"ALIYUN_TOKEN_ERROR",
				message,
				HttpStatus.BAD_GATEWAY
		);
	}

	private String ensureTrailingSlash(String endpoint) {
		return endpoint.endsWith("/") ? endpoint : endpoint + "/";
	}

	public static String percentEncode(String value) {
		return URLEncoder.encode(value, StandardCharsets.UTF_8)
				.replace("+", "%20")
				.replace("*", "%2A")
				.replace("%7E", "~");
	}

	private record CachedToken(String value, Instant refreshAt) {
	}
}
