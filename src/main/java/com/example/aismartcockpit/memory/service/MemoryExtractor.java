package com.example.aismartcockpit.memory.service;

import com.example.aismartcockpit.memory.model.MemoryCandidate;
import com.example.aismartcockpit.memory.model.MemorySource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.text.Normalizer;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class MemoryExtractor {

	private static final Pattern DEFAULT_TEMPERATURE = Pattern.compile(
			"(?:以后|今后|每次|记住).{0,16}?(\\d{1,2})\\s*(?:度|℃)"
	);
	private static final Pattern LONG_TERM_TRIGGER = Pattern.compile(
			"以后|今后|每次|记住|默认"
	);

	private final ObjectMapper objectMapper;

	public MemoryExtractor(ObjectMapper objectMapper) {
		this.objectMapper = objectMapper;
	}

	public Optional<MemoryCandidate> extract(String message) {
		String normalized = normalize(message);
		Matcher temperature = DEFAULT_TEMPERATURE.matcher(normalized);
		if (temperature.find() && mentionsTemperature(normalized)) {
			return Optional.of(candidate(
					MemoryPolicy.DEFAULT_AC_TEMPERATURE,
					objectMapper.createObjectNode()
							.put("temperature", Integer.parseInt(
									temperature.group(1)
							))
							.put("unit", "C"),
					MemorySource.EXPLICIT,
					0.99,
					false
			));
		}

		if (mentionsSeat(normalized)) {
			boolean negative = normalized.contains("不要")
					|| normalized.contains("别开")
					|| normalized.contains("关闭");
			boolean longTerm = LONG_TERM_TRIGGER.matcher(normalized).find();
			if (longTerm) {
				return Optional.of(candidate(
						MemoryPolicy.PREFERRED_SEAT_VENTILATION,
						objectMapper.createObjectNode()
								.put("enabled", !negative)
								.put("level", negative ? 0 : 1),
						MemorySource.EXPLICIT,
						0.98,
						false
				));
			}
		}

		if (normalized.contains("简洁") || normalized.contains("简短")) {
			return Optional.of(candidate(
					MemoryPolicy.ASSISTANT_RESPONSE_STYLE,
					objectMapper.createObjectNode().put("style", "BRIEF"),
					MemorySource.EXPLICIT,
					0.96,
					false
			));
		}
		if (normalized.contains("详细")) {
			return Optional.of(candidate(
					MemoryPolicy.ASSISTANT_RESPONSE_STYLE,
					objectMapper.createObjectNode().put("style", "DETAILED"),
					MemorySource.EXPLICIT,
					0.96,
					false
			));
		}
		if (normalized.contains("太啰嗦")
				|| normalized.contains("回答太长")) {
			return Optional.of(candidate(
					MemoryPolicy.ASSISTANT_RESPONSE_STYLE,
					objectMapper.createObjectNode().put("style", "BRIEF"),
					MemorySource.INFERRED,
					0.72,
					true
			));
		}
		return Optional.empty();
	}

	private MemoryCandidate candidate(
			String key,
			Object value,
			MemorySource source,
			double confidence,
			boolean needsConfirmation
	) {
		return new MemoryCandidate(
				key,
				objectMapper.writeValueAsString(value),
				source,
				confidence,
				needsConfirmation
		);
	}

	private boolean mentionsTemperature(String message) {
		return message.contains("空调")
				|| message.contains("温度")
				|| message.contains("默认");
	}

	private boolean mentionsSeat(String message) {
		return message.contains("座椅通风") || message.contains("通风");
	}

	private String normalize(String message) {
		return Normalizer.normalize(message, Normalizer.Form.NFKC)
				.replaceAll("\\s+", "");
	}
}
