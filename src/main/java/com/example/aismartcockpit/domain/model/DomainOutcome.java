package com.example.aismartcockpit.domain.model;

import com.example.aismartcockpit.assistant.model.AgentAction;

import java.util.List;

public record DomainOutcome(
		boolean handled,
		String reply,
		String spokenText,
		List<AgentAction> actions,
		List<DomainCard> cards,
		boolean requiresConfirmation
) {

	public DomainOutcome {
		actions = actions == null ? List.of() : List.copyOf(actions);
		cards = cards == null ? List.of() : List.copyOf(cards);
	}

	public static DomainOutcome unhandled() {
		return new DomainOutcome(false, "", "", List.of(), List.of(), false);
	}
}
