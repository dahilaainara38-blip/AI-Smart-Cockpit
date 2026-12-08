package com.example.aismartcockpit.assistant.pipeline;

import com.example.aismartcockpit.assistant.model.AgentAction;
import com.example.aismartcockpit.assistant.model.AgentIntent;
import com.example.aismartcockpit.domain.model.DomainCard;

import java.util.List;

public record TurnPlan(
		Kind kind,
		String source,
		AgentIntent intent,
		List<AgentAction> actions,
		String reply,
		String spokenText,
		List<DomainCard> cards
) {

	public enum Kind {
		REPLY_ONLY,
		CLEAR_PENDING_AND_REPLY,
		EXECUTE_ACTIONS,
		PROPOSE_ACTIONS
	}

	public TurnPlan {
		actions = actions == null ? List.of() : List.copyOf(actions);
		cards = cards == null ? List.of() : List.copyOf(cards);
	}

	public static TurnPlan reply(
			String source,
			AgentIntent intent,
			String reply
	) {
		return reply(source, intent, reply, reply, List.of());
	}

	public static TurnPlan reply(
			String source,
			AgentIntent intent,
			String reply,
			String spokenText,
			List<DomainCard> cards
	) {
		return new TurnPlan(
				Kind.REPLY_ONLY,
				source,
				intent,
				List.of(),
				reply,
				spokenText == null ? reply : spokenText,
				cards
		);
	}

	public static TurnPlan clearPendingAndReply(
			String source,
			AgentIntent intent,
			String reply
	) {
		return new TurnPlan(
				Kind.CLEAR_PENDING_AND_REPLY,
				source,
				intent,
				List.of(),
				reply,
				reply,
				List.of()
		);
	}

	public static TurnPlan execute(
			String source,
			AgentIntent intent,
			List<AgentAction> actions,
			String replyOverride,
			String spokenTextOverride,
			List<DomainCard> cards
	) {
		return new TurnPlan(
				Kind.EXECUTE_ACTIONS,
				source,
				intent,
				actions,
				replyOverride,
				spokenTextOverride,
				cards
		);
	}

	public static TurnPlan propose(
			String source,
			AgentIntent intent,
			List<AgentAction> actions
	) {
		return new TurnPlan(
				Kind.PROPOSE_ACTIONS,
				source,
				intent,
				actions,
				null,
				null,
				List.of()
		);
	}
}
