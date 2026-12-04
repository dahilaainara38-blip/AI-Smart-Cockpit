package com.example.aismartcockpit.memory.service;

import com.example.aismartcockpit.assistant.entity.AssistantMessageEntity;
import com.example.aismartcockpit.assistant.entity.AssistantSessionContextEntity;
import com.example.aismartcockpit.assistant.repository.AssistantMessageRepository;
import com.example.aismartcockpit.assistant.repository.AssistantSessionContextRepository;
import com.example.aismartcockpit.command.model.CommandExecutionResult;
import com.example.aismartcockpit.memory.model.MemoryContext;
import com.example.aismartcockpit.memory.model.RecentOperationView;
import com.example.aismartcockpit.vehicle.service.VehicleControlService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.time.Duration;
import java.time.LocalDateTime;

@Service
public class MemoryContextBuilder {

	private static final Duration WORKING_MEMORY_TTL = Duration.ofMinutes(10);

	private final SessionSummaryService summaryService;
	private final MemoryService memoryService;
	private final AssistantMessageRepository messageRepository;
	private final AssistantSessionContextRepository contextRepository;
	private final VehicleControlService vehicleControlService;
	private final ObjectMapper objectMapper;

	public MemoryContextBuilder(
			SessionSummaryService summaryService,
			MemoryService memoryService,
			AssistantMessageRepository messageRepository,
			AssistantSessionContextRepository contextRepository,
			VehicleControlService vehicleControlService,
			ObjectMapper objectMapper
	) {
		this.summaryService = summaryService;
		this.memoryService = memoryService;
		this.messageRepository = messageRepository;
		this.contextRepository = contextRepository;
		this.vehicleControlService = vehicleControlService;
		this.objectMapper = objectMapper;
	}

	@Transactional
	public MemoryContext build(
			String userId,
			String vehicleId,
			String sessionId
	) {
		AssistantSessionContextEntity context = contextRepository
				.findById(sessionId)
				.orElse(null);
		List<String> activeItems = readActiveItems(context);
		List<RecentOperationView> operations =
				recentOperations(sessionId);
		return new MemoryContext(
				summaryService.summaryText(sessionId),
				memoryService.activePreferences(userId, vehicleId),
				operations,
				context == null ? null : context.getActiveItemType(),
				activeItems,
				context == null ? null : context.getActiveIndex()
		);
	}

	private List<RecentOperationView> recentOperations(String sessionId) {
		List<AssistantMessageEntity> messages = messageRepository
				.findTop20BySessionIdAndCommandIdIsNotNullOrderByCreatedAtDesc(
						sessionId
				);
		List<RecentOperationView> operations = new ArrayList<>();
		for (AssistantMessageEntity message : messages) {
			if (operations.size() >= 5) {
				break;
			}
			CommandExecutionResult command = vehicleControlService
					.findCommand(message.getCommandId())
					.orElse(null);
			if (command != null) {
				operations.add(new RecentOperationView(
						command.commandId(),
						command.commandType().name(),
						command.status().name(),
						describe(command)
				));
			}
		}
		return operations;
	}

	private String describe(CommandExecutionResult command) {
		if (command.state() == null) {
			return command.message();
		}
		return switch (command.commandType()) {
			case SET_CLIMATE_TEMPERATURE ->
					"空调温度设为"
							+ command.state().climate().temperature() + "摄氏度";
			case SET_CLIMATE_POWER -> command.state().climate().power()
					? "打开空调"
					: "关闭空调";
			case SET_CLIMATE_MODE ->
					"空调模式设为" + command.state().climate().mode();
			case SET_CLIMATE_FAN_LEVEL ->
					"风速设为"
							+ command.state().climate().fanLevel() + "档";
			case SET_AIR_CARE_MODE ->
					"空气护理设为"
							+ command.state().airCare().mode()
							+ "，湿度"
							+ command.state().airCare().humidity() + "%";
			case SET_SEAT_VENTILATION ->
					"座椅通风设为"
							+ command.state().seat().ventilation() + "档";
			case SET_WINDOW_POSITION -> "调整全部车窗开度";
			case SET_AMBIENT_LIGHT -> command.state().ambientLight().power()
					? "打开氛围灯"
					: "关闭氛围灯";
			case SET_DOOR_LOCK -> command.state().doors().locked()
					? "锁定车门"
					: "解锁车门";
			case SET_VOLUME -> "音量设为"
					+ command.state().audio().volume()
					+ (command.state().audio().muted() ? "，已静音" : "");
			case SET_MEDIA_PLAYBACK -> command.state().audio().playing()
					? "播放" + command.state().audio().track()
					: "暂停音乐";
		};
	}

	private List<String> readActiveItems(
			AssistantSessionContextEntity context
	) {
		if (context == null
				|| context.getActiveItemsJson() == null
				|| context.getActiveItemsJson().isBlank()
				|| context.getActiveItemsUpdatedAt() == null
				|| context.getActiveItemsUpdatedAt()
						.isBefore(LocalDateTime.now().minus(
								WORKING_MEMORY_TTL
						))) {
			return List.of();
		}
		try {
			JsonNode items = objectMapper.readTree(context.getActiveItemsJson());
			List<String> values = new ArrayList<>();
			for (JsonNode item : items) {
				String label = item.path("label").asString("");
				String value = item.path("value").asString("");
				values.add(label.isBlank()
						? value
						: label + "：" + value);
			}
			return values;
		}
		catch (JacksonException exception) {
			throw new IllegalStateException(
					"invalid active items JSON",
					exception
			);
		}
	}
}
