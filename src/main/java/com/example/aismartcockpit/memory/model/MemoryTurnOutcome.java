package com.example.aismartcockpit.memory.model;

import com.example.aismartcockpit.assistant.model.AgentAction;

import java.util.List;

public record MemoryTurnOutcome(
		boolean handled,
		String reply,
		List<AgentAction> actions
) {

	public MemoryTurnOutcome {
		actions = actions == null ? List.of() : List.copyOf(actions);
	}

	public static MemoryTurnOutcome unhandled() {
		return new MemoryTurnOutcome(false, "", List.of());
	}
}
