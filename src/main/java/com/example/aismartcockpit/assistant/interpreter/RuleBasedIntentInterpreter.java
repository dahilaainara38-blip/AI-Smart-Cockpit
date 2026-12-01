package com.example.aismartcockpit.assistant.interpreter;

import com.example.aismartcockpit.assistant.model.AgentAction;
import com.example.aismartcockpit.assistant.model.AgentIntent;
import com.example.aismartcockpit.assistant.model.InterpretationContext;
import com.example.aismartcockpit.assistant.model.InterpretationResult;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class RuleBasedIntentInterpreter implements IntentInterpreter {

	private static final Pattern ABSOLUTE_TEMPERATURE = Pattern.compile(
			"(?:空调|温度)?.{0,8}?(\\d{1,2})\\s*(?:度|℃)"
	);
	private static final Pattern SEAT_VENTILATION = Pattern.compile(
			"(?:座椅通风|通风).{0,6}?([0-3一二三])"
	);
	private static final Pattern CLIMATE_POWER_ON = Pattern.compile(
			"(?:打开|开启)空调|空调(?:打开|开启)"
	);
	private static final Pattern CLIMATE_POWER_OFF = Pattern.compile(
			"(?:关闭|关掉)空调|空调(?:关闭|关掉)"
	);

	private final ObjectMapper objectMapper;

	public RuleBasedIntentInterpreter(ObjectMapper objectMapper) {
		this.objectMapper = objectMapper;
	}

	@Override
	public InterpretationResult interpret(InterpretationContext context) {
		String normalized = Normalizer.normalize(context.message(), Normalizer.Form.NFKC)
				.replaceAll("\\s+", "");

		List<AgentAction> actions = new ArrayList<>();
		Matcher matcher = ABSOLUTE_TEMPERATURE.matcher(normalized);
		if (matcher.find()) {
			actions.add(climateTemperature(
					Integer.parseInt(matcher.group(1))
			));
		}
		else if (normalized.contains("调低") || normalized.contains("降低")) {
			actions.add(climateRelativeTemperature(-1));
		}
		else if (normalized.contains("调高") || normalized.contains("升高")) {
			actions.add(climateRelativeTemperature(1));
		}

		if (CLIMATE_POWER_ON.matcher(normalized).find()) {
			actions.add(climatePower(true));
		}
		else if (CLIMATE_POWER_OFF.matcher(normalized).find()) {
			actions.add(climatePower(false));
		}

		Matcher ventilationMatcher = SEAT_VENTILATION.matcher(normalized);
		if (ventilationMatcher.find()) {
			actions.add(seatVentilation(level(ventilationMatcher.group(1))));
		}
		else if (normalized.contains("打开座椅通风")
				|| normalized.contains("开启座椅通风")) {
			actions.add(seatVentilation(1));
		}

		if (!actions.isEmpty()) {
			return result(AgentIntent.executeActions(actions));
		}

		if (normalized.contains("有点热") || normalized.contains("太热")) {
			return result(AgentIntent.proposeActions(List.of(
					climateRelativeTemperature(-1)
			)));
		}
		if (normalized.contains("有点冷") || normalized.contains("太冷")) {
			return result(AgentIntent.proposeActions(List.of(
					climateRelativeTemperature(1)
			)));
		}
		return result(AgentIntent.unsupported());
	}

	private AgentAction climateTemperature(int temperature) {
		return new AgentAction(
				"set_climate_temperature",
				objectMapper.createObjectNode().put("temperature", temperature)
		);
	}

	private AgentAction climateRelativeTemperature(int delta) {
		return new AgentAction(
				"set_climate_temperature",
				objectMapper.createObjectNode().put("delta", delta)
		);
	}

	private AgentAction climatePower(boolean power) {
		return new AgentAction(
				"set_climate_power",
				objectMapper.createObjectNode().put("power", power)
		);
	}

	private AgentAction seatVentilation(int level) {
		return new AgentAction(
				"set_seat_ventilation",
				objectMapper.createObjectNode().put("level", level)
		);
	}

	private int level(String value) {
		return switch (value) {
			case "一" -> 1;
			case "二" -> 2;
			case "三" -> 3;
			default -> Integer.parseInt(value);
		};
	}

	private InterpretationResult result(AgentIntent intent) {
		return new InterpretationResult(intent, "RULE_BASED");
	}
}
