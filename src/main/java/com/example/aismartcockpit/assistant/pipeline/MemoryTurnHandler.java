package com.example.aismartcockpit.assistant.pipeline;

import com.example.aismartcockpit.assistant.model.AgentIntent;
import com.example.aismartcockpit.memory.model.MemoryTurnOutcome;
import com.example.aismartcockpit.memory.service.MemoryTurnService;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@Order(20)
public class MemoryTurnHandler implements TurnHandler {

	private final MemoryTurnService memoryTurnService;

	public MemoryTurnHandler(MemoryTurnService memoryTurnService) {
		this.memoryTurnService = memoryTurnService;
	}

	@Override
	public Optional<TurnPlan> handle(TurnExecutionContext context) {
		MemoryTurnOutcome outcome = memoryTurnService.handle(
				context.message(),
				context.userId(),
				context.vehicleId(),
				context.sessionId(),
				context.userMessageId()
		);
		if (!outcome.handled()) {
			return Optional.empty();
		}
		if (outcome.actions().isEmpty()) {
			return Optional.of(TurnPlan.reply(
					"MEMORY_SERVICE",
					AgentIntent.memoryOperation(),
					outcome.reply()
			));
		}
		return Optional.of(TurnPlan.execute(
				"MEMORY_SERVICE",
				AgentIntent.executeActions(outcome.actions()),
				outcome.actions(),
				outcome.reply(),
				outcome.reply(),
				List.of()
		));
	}
}
