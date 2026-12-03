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
import java.util.List;

@Service
public class MemoryTurnService {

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
