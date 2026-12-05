package com.example.aismartcockpit.memory.service;

import com.example.aismartcockpit.assistant.model.AgentAction;
import com.example.aismartcockpit.memory.model.MemoryContext;
import com.example.aismartcockpit.memory.model.MemoryExtractionResult;
import com.example.aismartcockpit.memory.model.MemoryPreferenceView;
import com.example.aismartcockpit.memory.model.MemoryTurnOutcome;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class MemoryTurnService {

	private static final Pattern PRICE = Pattern.compile("¥(\\d+(?:\\.\\d+)?)");
	private static final Pattern RATING = Pattern.compile("(\\d+(?:\\.\\d+)?)分");
	private static final Pattern DISTANCE = Pattern.compile(
			"(\\d+(?:\\.\\d+)?)(km|m)"
	);

	private final MemoryService memoryService;
	private final MemoryContextBuilder contextBuilder;
	private final ObjectMapper objectMapper;

	public MemoryTurnService(
			MemoryService memoryService,
			MemoryContextBuilder contextBuilder,
			ObjectMapper objectMapper
	) {
		this.memoryService = memoryService;
		this.contextBuilder = contextBuilder;
		this.objectMapper = objectMapper;
	}

	public MemoryTurnOutcome handle(
			String message,
			String userId,
			String vehicleId,
			String sessionId,
			String sourceMessageId
	) {
		MemoryExtractionResult extraction = memoryService.extractAndStore(
				message,
				userId,
				vehicleId,
				sessionId,
				sourceMessageId
		);
		if (extraction.created()) {
			return new MemoryTurnOutcome(
					true,
					extraction.reply(),
					List.of()
			);
		}

		String normalized = normalize(message);
		MemoryContext context = contextBuilder.build(
				userId,
				vehicleId,
				sessionId
		);
		MemoryTurnOutcome recentOperation =
				describeRecentOperation(normalized, context);
		if (recentOperation.handled()) {
			return recentOperation;
		}
		MemoryTurnOutcome reference = describeReference(normalized, context);
		if (reference.handled()) {
			return reference;
		}
		return applyPreference(normalized, context);
	}

	private MemoryTurnOutcome describeRecentOperation(
			String message,
			MemoryContext context
	) {
		if (!message.contains("刚才")
				&& !message.contains("上一项操作")
				&& !message.contains("上次操作")) {
			return MemoryTurnOutcome.unhandled();
		}
		if (context.recentOperations().isEmpty()) {
			return new MemoryTurnOutcome(
					true,
					"当前会话还没有已执行的车辆操作。",
					List.of()
			);
		}
		var latest = context.recentOperations().getFirst();
		return new MemoryTurnOutcome(
				true,
				"刚才最后执行的是" + latest.description()
						+ "，结果为" + latest.status() + "。",
				List.of()
		);
	}

	private MemoryTurnOutcome describeReference(
			String message,
			MemoryContext context
	) {
		String referenced = preferredReference(message, context.activeItems());
		if (referenced != null) {
			return new MemoryTurnOutcome(
					true,
					"您指的是" + referenced + "。",
					List.of()
			);
		}
		int index = ordinal(message);
		if (index < 0
				|| context.activeItems().isEmpty()
				|| index >= context.activeItems().size()) {
			return MemoryTurnOutcome.unhandled();
		}
		String item = context.activeItems().get(index);
		return new MemoryTurnOutcome(
				true,
				"第" + (index + 1) + "个是" + item + "。",
				List.of()
		);
	}

	private String preferredReference(String message, List<String> items) {
		if (items.isEmpty()) {
			return null;
		}
		if (message.contains("便宜")) {
			return items.stream()
					.min(Comparator.comparingDouble(item ->
							metric(item, PRICE, 1, Double.MAX_VALUE)
					))
					.orElse(null);
		}
		if (message.contains("评分最高")
				|| message.contains("评价最好")
				|| message.contains("最好吃")) {
			return items.stream()
					.max(Comparator.comparingDouble(item ->
							metric(item, RATING, 1, -Double.MAX_VALUE)
					))
					.orElse(null);
		}
		if (message.contains("最近") || message.contains("离我最近")) {
			return items.stream()
					.min(Comparator.comparingDouble(this::distanceMeters))
					.orElse(null);
		}
		return null;
	}

	private double metric(
			String item,
			Pattern pattern,
			int group,
			double fallback
	) {
		Matcher matcher = pattern.matcher(item);
		return matcher.find()
				? Double.parseDouble(matcher.group(group))
				: fallback;
	}

	private double distanceMeters(String item) {
		Matcher matcher = DISTANCE.matcher(item);
		if (!matcher.find()) {
			return Double.MAX_VALUE;
		}
		double value = Double.parseDouble(matcher.group(1));
		return "km".equals(matcher.group(2)) ? value * 1_000 : value;
	}

	private MemoryTurnOutcome applyPreference(
			String message,
			MemoryContext context
	) {
		boolean generic = message.contains("按我的习惯")
				|| message.contains("按我的偏好");
		boolean temperatureRequested = generic
				|| message.contains("默认温度")
				|| message.contains("常用温度");
		boolean seatRequested = generic
				|| message.contains("默认座椅")
				|| message.contains("常用座椅");
		List<AgentAction> actions = new ArrayList<>();
		for (MemoryPreferenceView preference : context.preferences()) {
			if (temperatureRequested
					&& MemoryPolicy.DEFAULT_AC_TEMPERATURE.equals(
							preference.memoryKey()
					)) {
				actions.add(new AgentAction(
						"set_climate_temperature",
						objectMapper.createObjectNode().put(
								"temperature",
								preference.value().path("temperature").asInt()
						)
				));
			}
			if (seatRequested
					&& MemoryPolicy.PREFERRED_SEAT_VENTILATION.equals(
							preference.memoryKey()
					)) {
				boolean enabled = preference.value()
						.path("enabled")
						.asBoolean();
				actions.add(new AgentAction(
						"set_seat_ventilation",
						objectMapper.createObjectNode().put(
								"level",
								enabled
										? preference.value().path("level").asInt()
										: 0
						)
				));
			}
		}
		if (actions.isEmpty()
				|| (!temperatureRequested && !seatRequested)) {
			return MemoryTurnOutcome.unhandled();
		}
		return new MemoryTurnOutcome(
				true,
				"好的，按您的长期偏好设置。",
				actions
		);
	}

	private int ordinal(String message) {
		if (message.contains("第一个") || message.contains("第1个")) {
			return 0;
		}
		if (message.contains("第二个") || message.contains("第2个")) {
			return 1;
		}
		if (message.contains("第三个") || message.contains("第3个")) {
			return 2;
		}
		return -1;
	}

	private String normalize(String message) {
		return Normalizer.normalize(message, Normalizer.Form.NFKC)
				.replaceAll("\\s+", "");
	}
}
