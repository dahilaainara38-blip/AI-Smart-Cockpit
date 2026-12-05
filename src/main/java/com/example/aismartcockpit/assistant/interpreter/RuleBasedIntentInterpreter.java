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
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class RuleBasedIntentInterpreter implements IntentInterpreter {

	private static final Pattern ABSOLUTE_TEMPERATURE = Pattern.compile(
			"(?:空调|温度)?.{0,8}?(\\d{1,2})\\s*(?:度|℃)"
	);
	private static final Pattern SEAT_VENTILATION = Pattern.compile(
			"(?:座椅通风|通风).{0,6}?([0-3一二两三])"
	);
	private static final Pattern CLIMATE_POWER_ON = Pattern.compile(
			"(?:打开|开启)空调|空调(?:打开|开启)"
	);
	private static final Pattern CLIMATE_POWER_OFF = Pattern.compile(
			"(?:关闭|关掉)空调|空调(?:关闭|关掉)"
	);
	private static final Pattern WINDOW_PERCENT = Pattern.compile(
			"车窗.{0,8}?(\\d{1,3})%"
	);
	private static final Pattern VOLUME = Pattern.compile(
			"音量.{0,8}?(\\d{1,3})"
	);
	private static final Pattern FAN_LEVEL = Pattern.compile(
			"(?:风速|风量).{0,8}?([0-5一二两三四五])"
	);
	private static final Pattern RELATIVE_TEMPERATURE = Pattern.compile(
			"(?:再)?(?:调)?(高|低)([一两二三四五\\d])度"
	);
	private static final Map<String, String> AMBIENT_COLORS = Map.ofEntries(
			Map.entry("蓝色", "#4A90E2"),
			Map.entry("冰川青", "#83C7C1"),
			Map.entry("青色", "#83C7C1"),
			Map.entry("暖铜", "#DC955D"),
			Map.entry("橙色", "#DC955D"),
			Map.entry("红色", "#D65C5C"),
			Map.entry("绿色", "#65B889"),
			Map.entry("紫色", "#A886D8"),
			Map.entry("白色", "#E8EFEA")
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
		else if ((matcher = RELATIVE_TEMPERATURE.matcher(normalized)).find()) {
			int delta = level(matcher.group(2));
			actions.add(climateRelativeTemperature(
					"高".equals(matcher.group(1)) ? delta : -delta
			));
		}
		else if ((normalized.contains("温度") || normalized.contains("空调"))
				&& (normalized.contains("调低") || normalized.contains("降低"))) {
			actions.add(climateRelativeTemperature(-1));
		}
		else if ((normalized.contains("温度") || normalized.contains("空调"))
				&& (normalized.contains("调高") || normalized.contains("升高"))) {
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

		Matcher windowMatcher = WINDOW_PERCENT.matcher(normalized);
		String requestedWindow = requestedWindow(normalized);
		if (windowMatcher.find()) {
			actions.add(windowPosition(
					requestedWindow,
					Integer.parseInt(windowMatcher.group(1))
			));
		}
		else if (!requestedWindow.equals("ALL")
				&& (normalized.contains("打开") || normalized.contains("开启"))) {
			actions.add(windowPosition(requestedWindow, 100));
		}
		else if (!requestedWindow.equals("ALL")
				&& (normalized.contains("关闭")
						|| normalized.contains("关掉")
						|| normalized.contains("关上"))) {
			actions.add(windowPosition(requestedWindow, 0));
		}
		else if (normalized.contains("打开车窗") || normalized.contains("开启车窗")) {
			actions.add(windowPosition("ALL", 100));
		}
		else if (normalized.contains("关闭车窗") || normalized.contains("关上车窗")) {
			actions.add(windowPosition("ALL", 0));
		}

		String ambientColor = normalized.contains("氛围灯")
				? requestedAmbientColor(normalized)
				: null;
		if (normalized.contains("关闭氛围灯")
				|| normalized.contains("关掉氛围灯")) {
			actions.add(ambientLight(false));
		}
		else if (ambientColor != null) {
			actions.add(ambientLightColor(ambientColor));
		}
		else if (normalized.contains("打开氛围灯")
				|| normalized.contains("开启氛围灯")) {
			actions.add(ambientLight(true));
		}

		if (normalized.contains("除湿")) {
			actions.add(climateMode("DRY"));
		}
		else if (normalized.contains("制冷模式")) {
			actions.add(climateMode("COOL"));
		}
		else if (normalized.contains("制热模式")) {
			actions.add(climateMode("HEAT"));
		}

		Matcher fanMatcher = FAN_LEVEL.matcher(normalized);
		if (fanMatcher.find()) {
			actions.add(fanLevel(level(fanMatcher.group(1))));
		}

		if (normalized.contains("打开加湿")
				|| normalized.contains("开启加湿")) {
			actions.add(airCare("HUMIDIFY"));
		}
		else if (normalized.contains("打开空气净化")
				|| normalized.contains("开启空气净化")) {
			actions.add(airCare("CLEAN"));
		}

		Matcher volumeMatcher = VOLUME.matcher(normalized);
		if (volumeMatcher.find()) {
			actions.add(volume(Integer.parseInt(volumeMatcher.group(1)), false));
		}
		else if (normalized.contains("取消静音")) {
			actions.add(volumeMuted(false));
		}
		else if (normalized.contains("静音")) {
			actions.add(volumeMuted(true));
		}
		else if (normalized.contains("音量调高")
				|| normalized.contains("音量大一点")) {
			actions.add(relativeVolume(10));
		}
		else if (normalized.contains("音量调低")
				|| normalized.contains("音量小一点")) {
			actions.add(relativeVolume(-10));
		}

		boolean requiresConfirmation = false;
		if (normalized.contains("解锁") || normalized.contains("开车门")) {
			actions.add(doorLock(false));
			requiresConfirmation = true;
		}
		else if (normalized.contains("锁车") || normalized.contains("锁定车门")) {
			actions.add(doorLock(true));
			requiresConfirmation = true;
		}

		if (!actions.isEmpty()) {
			return result(requiresConfirmation
					? AgentIntent.proposeActions(actions)
					: AgentIntent.executeActions(actions));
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
		if (normalized.contains("有点闷")
				|| normalized.contains("太闷")
				|| normalized.contains("空气不流通")) {
			return result(AgentIntent.proposeActions(List.of(
					climateMode("FAN")
			)));
		}
		if (normalized.matches(".*(?:嗓子|喉咙).{0,4}干.*")) {
			return result(AgentIntent.proposeActions(List.of(
					airCare("HUMIDIFY")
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

	private AgentAction windowPosition(String position, int percent) {
		return new AgentAction(
				"set_window_position",
				objectMapper.createObjectNode()
						.put("position", position)
						.put("percent", percent)
		);
	}

	private AgentAction ambientLight(boolean power) {
		return new AgentAction(
				"set_ambient_light",
				objectMapper.createObjectNode().put("power", power)
		);
	}

	private AgentAction ambientLightColor(String color) {
		return new AgentAction(
				"set_ambient_light",
				objectMapper.createObjectNode()
						.put("power", true)
						.put("color", color)
		);
	}

	private AgentAction doorLock(boolean locked) {
		return new AgentAction(
				"set_door_lock",
				objectMapper.createObjectNode().put("locked", locked)
		);
	}

	private AgentAction climateMode(String mode) {
		return new AgentAction(
				"set_climate_mode",
				objectMapper.createObjectNode().put("mode", mode)
		);
	}

	private AgentAction fanLevel(int level) {
		return new AgentAction(
				"set_climate_fan_level",
				objectMapper.createObjectNode().put("level", level)
		);
	}

	private AgentAction airCare(String mode) {
		return new AgentAction(
				"set_air_care_mode",
				objectMapper.createObjectNode()
						.put("mode", mode)
						.put("humidity", "HUMIDIFY".equals(mode) ? 55 : 45)
		);
	}

	private AgentAction volume(int volume, boolean muted) {
		return new AgentAction(
				"set_volume",
				objectMapper.createObjectNode()
						.put("volume", volume)
						.put("muted", muted)
		);
	}

	private AgentAction relativeVolume(int delta) {
		return new AgentAction(
				"set_volume",
				objectMapper.createObjectNode().put("delta", delta)
		);
	}

	private AgentAction volumeMuted(boolean muted) {
		return new AgentAction(
				"set_volume",
				objectMapper.createObjectNode().put("muted", muted)
		);
	}

	private int level(String value) {
		return switch (value) {
			case "一" -> 1;
			case "二" -> 2;
			case "两" -> 2;
			case "三" -> 3;
			case "四" -> 4;
			case "五" -> 5;
			default -> Integer.parseInt(value);
		};
	}

	private String requestedWindow(String message) {
		if (!message.contains("车窗")) {
			return "ALL";
		}
		if (message.contains("左前") || message.contains("主驾")) {
			return "FRONT_LEFT";
		}
		if (message.contains("右前") || message.contains("副驾")) {
			return "FRONT_RIGHT";
		}
		if (message.contains("左后")) {
			return "REAR_LEFT";
		}
		if (message.contains("右后")) {
			return "REAR_RIGHT";
		}
		return "ALL";
	}

	private String requestedAmbientColor(String message) {
		for (Map.Entry<String, String> entry : AMBIENT_COLORS.entrySet()) {
			if (message.contains(entry.getKey())) {
				return entry.getValue();
			}
		}
		return null;
	}

	private InterpretationResult result(AgentIntent intent) {
		return new InterpretationResult(intent, "RULE_BASED");
	}
}
