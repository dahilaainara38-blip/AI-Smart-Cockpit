package com.example.aismartcockpit.memory.service;

import com.example.aismartcockpit.common.error.BusinessException;
import com.example.aismartcockpit.memory.model.MemoryCandidate;
import com.example.aismartcockpit.memory.model.MemoryPreferenceView;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.Set;

@Component
public class MemoryPolicy {

	public static final String DEFAULT_AC_TEMPERATURE =
			"default_ac_temperature";
	public static final String PREFERRED_SEAT_VENTILATION =
			"preferred_seat_ventilation";
	public static final String ASSISTANT_RESPONSE_STYLE =
			"assistant_response_style";

	private static final Set<String> ALLOWED_KEYS = Set.of(
			DEFAULT_AC_TEMPERATURE,
			PREFERRED_SEAT_VENTILATION,
			ASSISTANT_RESPONSE_STYLE
	);

	private final ObjectMapper objectMapper;

	public MemoryPolicy(ObjectMapper objectMapper) {
		this.objectMapper = objectMapper;
	}

	public void validate(MemoryCandidate candidate) {
		if (candidate == null || !ALLOWED_KEYS.contains(candidate.memoryKey())) {
			throw invalid("unsupported memory key");
		}
		JsonNode value = parse(candidate.valueJson());
		switch (candidate.memoryKey()) {
			case DEFAULT_AC_TEMPERATURE -> {
				JsonNode temperature = value.get("temperature");
				if (temperature == null
						|| !temperature.isIntegralNumber()
						|| temperature.asInt() < 16
						|| temperature.asInt() > 30) {
					throw invalid("memory temperature must be between 16 and 30");
				}
			}
			case PREFERRED_SEAT_VENTILATION -> {
				JsonNode enabled = value.get("enabled");
				JsonNode level = value.get("level");
				if (enabled == null || !enabled.isBoolean()) {
					throw invalid("seat ventilation enabled must be boolean");
				}
				if (level == null
						|| !level.isIntegralNumber()
						|| level.asInt() < 0
						|| level.asInt() > 3) {
					throw invalid("seat ventilation level must be 0 to 3");
				}
			}
			case ASSISTANT_RESPONSE_STYLE -> {
				JsonNode style = value.get("style");
				if (style == null
						|| !style.isString()
						|| (!"BRIEF".equals(style.asString())
								&& !"DETAILED".equals(style.asString()))) {
					throw invalid("response style must be BRIEF or DETAILED");
				}
			}
			default -> throw invalid("unsupported memory key");
		}
	}

	public MemoryPreferenceView view(String key, String valueJson) {
		JsonNode value = parse(valueJson);
		String display = switch (key) {
			case DEFAULT_AC_TEMPERATURE ->
					value.path("temperature").asInt() + "°C";
			case PREFERRED_SEAT_VENTILATION -> value.path("enabled").asBoolean()
					? "开启，" + value.path("level").asInt() + "档"
					: "关闭";
			case ASSISTANT_RESPONSE_STYLE ->
					"BRIEF".equals(value.path("style").asString())
							? "简洁回答"
							: "详细回答";
			default -> value.toString();
		};
		return new MemoryPreferenceView(key, value, display);
	}

	public JsonNode parse(String valueJson) {
		try {
			JsonNode value = objectMapper.readTree(valueJson);
			if (value == null || !value.isObject()) {
				throw invalid("memory value must be a JSON object");
			}
			return value;
		}
		catch (JacksonException exception) {
			throw invalid("memory value is not valid JSON");
		}
	}

	private BusinessException invalid(String message) {
		return new BusinessException(
				"INVALID_MEMORY",
				message,
				HttpStatus.BAD_REQUEST
		);
	}
}
