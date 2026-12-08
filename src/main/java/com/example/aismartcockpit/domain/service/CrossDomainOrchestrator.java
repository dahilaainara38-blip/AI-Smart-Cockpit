package com.example.aismartcockpit.domain.service;

import com.example.aismartcockpit.assistant.interpreter.RuleBasedIntentInterpreter;
import com.example.aismartcockpit.assistant.model.AgentAction;
import com.example.aismartcockpit.assistant.model.AgentIntent;
import com.example.aismartcockpit.assistant.model.AgentIntentType;
import com.example.aismartcockpit.assistant.model.InterpretationContext;
import com.example.aismartcockpit.common.context.CockpitRequestContext;
import com.example.aismartcockpit.domain.model.DomainCard;
import com.example.aismartcockpit.domain.model.DomainOutcome;
import com.example.aismartcockpit.domain.service.MockMusicService.MusicTrack;
import com.example.aismartcockpit.domain.service.MockRestaurantService.Restaurant;
import com.example.aismartcockpit.domain.service.MockWeatherService.WeatherResult;
import com.example.aismartcockpit.eval.model.EvalToolCall;
import com.example.aismartcockpit.eval.trace.EvalTraceContext;
import com.example.aismartcockpit.device.model.AudioState;
import com.example.aismartcockpit.vehicle.service.VehicleControlService;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;

@Service
public class CrossDomainOrchestrator {

	private static final List<String> MUSIC_START_MARKERS = List.of(
			"播放音乐",
			"放点音乐",
			"放音乐",
			"来点音乐",
			"听歌",
			"听音乐",
			"想听"
	);
	private static final List<String> MUSIC_STOP_MARKERS = List.of(
			"暂停音乐",
			"停止音乐",
			"关闭音乐",
			"不放音乐",
			"别放音乐",
			"不要放音乐"
	);
	private static final List<String> MUSIC_SWITCH_MARKERS = List.of(
			"换一个歌手",
			"换个歌手",
			"换一首",
			"下一首"
	);

	private final MockWeatherService weatherService;
	private final MockMusicService musicService;
	private final MockRestaurantService restaurantService;
	private final RuleBasedIntentInterpreter ruleInterpreter;
	private final VehicleControlService vehicleControlService;
	private final ObjectMapper objectMapper;

	public CrossDomainOrchestrator(
			MockWeatherService weatherService,
			MockMusicService musicService,
			MockRestaurantService restaurantService,
			RuleBasedIntentInterpreter ruleInterpreter,
			VehicleControlService vehicleControlService,
			ObjectMapper objectMapper
	) {
		this.weatherService = weatherService;
		this.musicService = musicService;
		this.restaurantService = restaurantService;
		this.ruleInterpreter = ruleInterpreter;
		this.vehicleControlService = vehicleControlService;
		this.objectMapper = objectMapper;
	}

	public DomainOutcome route(InterpretationContext context) {
		return route(context, CockpitRequestContext.DEFAULT_VEHICLE_ID);
	}

	public DomainOutcome route(InterpretationContext context, String vehicleId) {
		String message = normalize(context.message());
		boolean weatherRequested = message.contains("天气")
				|| message.contains("下雨")
				|| message.contains("下雪")
				|| message.contains("气温");
		boolean restaurantRequested = message.contains("餐厅")
				|| message.contains("吃饭")
				|| message.contains("美食")
				|| message.contains("附近吃");
		boolean musicRequested = hasAny(message, MUSIC_START_MARKERS)
				|| hasAny(message, MUSIC_STOP_MARKERS)
				|| hasAny(message, MUSIC_SWITCH_MARKERS)
				|| musicService.matchesCatalog(message);
		boolean conditionalWeather = (message.contains("如果")
				|| message.contains("要是"))
				&& message.contains("下雨");

		if (!weatherRequested
				&& !restaurantRequested
				&& !musicRequested
				&& !conditionalWeather) {
			return DomainOutcome.unhandled();
		}
		if (conditionalWeather) {
			return routeConditional(context, message);
		}
		return routeDirect(context, message, weatherRequested,
				restaurantRequested, musicRequested, vehicleId);
	}

	private DomainOutcome routeDirect(
			InterpretationContext context,
			String message,
			boolean weatherRequested,
			boolean restaurantRequested,
			boolean musicRequested,
			String vehicleId
	) {
		AgentIntent ruleIntent = ruleInterpreter.interpret(context).intent();
		List<AgentAction> actions = new ArrayList<>(
				ruleActions(ruleIntent)
		);
		List<DomainCard> cards = new ArrayList<>();
		List<String> replies = new ArrayList<>();
		String city = weatherService.resolveCity(message);

		if (weatherRequested) {
			long started = System.nanoTime();
			String dateLabel = message.contains("今天") ? "今天" : "明天";
			WeatherResult weather = weatherService.forecast(city, dateLabel);
			recordDomainTool(
					"get_weather",
					objectMapper.createObjectNode().put("city", city),
					weather,
					started
			);
			cards.add(weatherService.card(weather));
			replies.add(weatherReply(weather));
		}

		if (restaurantRequested) {
			long started = System.nanoTime();
			List<Restaurant> restaurants = restaurantService.nearby(city);
			recordDomainTool(
					"find_restaurants",
					objectMapper.createObjectNode().put("city", city),
					restaurants,
					started
			);
			cards.add(restaurantService.card(city, restaurants));
			replies.add("已按距离整理了" + city + "附近餐厅。");
		}

		if (musicRequested) {
			boolean switching = hasAny(message, MUSIC_SWITCH_MARKERS);
			boolean catalogSelection = musicService.matchesCatalog(message);
			boolean playing = switching
					|| catalogSelection
					|| !hasAny(message, MUSIC_STOP_MARKERS);
			MusicTrack track = switching
					? musicService.nextDifferentArtist(currentArtist(vehicleId))
					: musicService.search(message);
			long started = System.nanoTime();
			recordDomainTool(
					switching ? "switch_music_artist" : "search_music",
					objectMapper.createObjectNode().put("query", message),
					track,
					started
			);
			actions.add(mediaAction(playing, track));
			cards.add(musicService.card(track, playing));
			replies.add(playing
					? (switching
							? "已切换到" + track.artist() + "的"
									+ track.title() + "。"
							: "开始播放" + track.title() + "。")
					: "已暂停音乐。");
		}

		String reply = replies.isEmpty()
				? "已完成跨域操作。"
				: String.join(" ", replies);
		return new DomainOutcome(
				true,
				reply,
				reply,
				actions,
				cards,
				ruleIntent.type() == AgentIntentType.PROPOSE_VEHICLE_ACTIONS
		);
	}

	private DomainOutcome routeConditional(
			InterpretationContext context,
			String message
	) {
		String city = weatherService.resolveCity(message);
		long started = System.nanoTime();
		WeatherResult weather = weatherService.tomorrow(city);
		recordDomainTool(
				"get_weather",
				objectMapper.createObjectNode().put("city", city),
				weather,
				started
		);

		boolean expectsRain = !message.contains("如果不下雨")
				&& !message.contains("要是不下雨");
		boolean conditionMatched = weather.rainExpected() == expectsRain;
		List<AgentAction> actions = new ArrayList<>();
		List<DomainCard> cards = new ArrayList<>();
		cards.add(weatherService.card(weather));
		boolean requiresConfirmation = false;

		if (conditionMatched) {
			requiresConfirmation = addConditionalActions(
					extractThenClause(message),
					context,
					actions,
					cards
			);
		}
		else {
			String elseClause = extractElseClause(message);
			if (!elseClause.isBlank()) {
				requiresConfirmation = addConditionalActions(
						elseClause,
						context,
						actions,
						cards
				);
			}
		}

		String actionText = describeConditionalActions(actions);
		String reply = weatherReply(weather) + " " + actionText + "。";
		String spokenText = weather.city() + weather.dateLabel()
				+ weather.condition() + "，气温"
				+ weather.lowCelsius() + "到"
				+ weather.highCelsius() + "摄氏度。"
				+ actionText + "。";
		return new DomainOutcome(
				true,
				reply,
				spokenText,
				actions,
				cards,
				requiresConfirmation
		);
	}

	private boolean addConditionalActions(
			String clause,
			InterpretationContext context,
			List<AgentAction> actions,
			List<DomainCard> cards
	) {
		if (clause.contains("不放音乐")
				|| clause.contains("别放音乐")
				|| clause.contains("不要放音乐")
				|| clause.contains("暂停音乐")
				|| clause.contains("关闭音乐")) {
			MusicTrack track = musicService.search(clause);
			actions.add(mediaAction(false, track));
			cards.add(musicService.card(track, false));
		}
		else if (hasAny(clause, MUSIC_START_MARKERS)) {
			MusicTrack track = musicService.search(clause);
			actions.add(mediaAction(true, track));
			cards.add(musicService.card(track, true));
		}

		AgentIntent branchIntent = ruleInterpreter.interpret(
				new InterpretationContext(
						clause,
						context.currentTemperature(),
						context.recentMessages(),
						null,
						null,
						context.memory()
				)
		).intent();
		actions.addAll(ruleActions(branchIntent));
		return branchIntent.type() == AgentIntentType.PROPOSE_VEHICLE_ACTIONS;
	}

	private List<AgentAction> ruleActions(AgentIntent intent) {
		if (intent.type() != AgentIntentType.EXECUTE_VEHICLE_ACTIONS
				&& intent.type() != AgentIntentType.PROPOSE_VEHICLE_ACTIONS) {
			return List.of();
		}
		return intent.actions();
	}

	private AgentAction mediaAction(boolean playing, MusicTrack track) {
		return new AgentAction(
				"set_media_playback",
				objectMapper.createObjectNode()
						.put("playing", playing)
						.put("track", track.title())
						.put("artist", track.artist())
		);
	}

	private String currentArtist(String vehicleId) {
		AudioState audio = vehicleControlService.getStatus(vehicleId)
				.state()
				.audio();
		return audio.artist();
	}

	private String weatherReply(WeatherResult weather) {
		return weather.city() + weather.dateLabel() + weather.condition()
				+ "，" + weather.lowCelsius() + "到"
				+ weather.highCelsius() + "摄氏度。";
	}

	private String extractElseClause(String message) {
		for (String marker : List.of("否则", "不然")) {
			int index = message.indexOf(marker);
			if (index >= 0) {
				return message.substring(index + marker.length());
			}
		}
		return "";
	}

	private String extractThenClause(String message) {
		int conditionalStart = message.contains("如果")
				? message.indexOf("如果")
				: message.indexOf("要是");
		if (conditionalStart < 0) {
			return message;
		}
		int thenIndex = message.indexOf("就", conditionalStart + 2);
		if (thenIndex < 0) {
			return message;
		}
		int elseIndex = message.length();
		for (String marker : List.of("否则", "不然")) {
			int candidate = message.indexOf(marker, thenIndex + 1);
			if (candidate >= 0) {
				elseIndex = Math.min(elseIndex, candidate);
			}
		}
		return message.substring(thenIndex + 1, elseIndex);
	}

	private String describeConditionalActions(List<AgentAction> actions) {
		if (actions.isEmpty()) {
			return "天气条件不满足，没有执行额外操作";
		}
		List<String> descriptions = new ArrayList<>();
		for (AgentAction action : actions) {
			if ("set_media_playback".equals(action.tool())) {
				descriptions.add(action.parameters().path("playing").asBoolean()
						? "开始播放音乐"
						: "音乐保持暂停");
			}
			else if ("set_climate_mode".equals(action.tool())) {
				String mode = action.parameters().path("mode").asString();
				descriptions.add("DRY".equals(mode)
						? "空调切换到除湿模式"
						: "空调模式已调整");
			}
			else if ("set_climate_power".equals(action.tool())) {
				descriptions.add(action.parameters().path("power").asBoolean()
						? "打开空调"
						: "关闭空调");
			}
			else if ("set_climate_temperature".equals(action.tool())) {
				descriptions.add("空调设置为"
						+ action.parameters().path("temperature").asInt()
						+ "摄氏度");
			}
			else {
				descriptions.add("完成一项车辆操作");
			}
		}
		return String.join("，", descriptions);
	}

	private boolean hasAny(String message, List<String> markers) {
		return markers.stream().anyMatch(message::contains);
	}

	private String normalize(String message) {
		return Normalizer.normalize(message, Normalizer.Form.NFKC)
				.replaceAll("\\s+", "")
				.replace('，', ',')
				.replace('。', '.');
	}

	private void recordDomainTool(
			String name,
			JsonNode arguments,
			Object result,
			long started
	) {
		EvalTraceContext.TraceState trace = EvalTraceContext.current();
		if (trace == null) {
			return;
		}
		EvalTraceContext.recordToolCall(new EvalToolCall(
				trace.toolCalls().size() + 1,
				name,
				arguments,
				"SUCCEEDED",
				result,
				null,
				null,
				null,
				(System.nanoTime() - started) / 1_000_000
		));
	}
}
