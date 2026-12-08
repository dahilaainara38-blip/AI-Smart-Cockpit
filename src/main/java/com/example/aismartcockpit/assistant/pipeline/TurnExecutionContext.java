package com.example.aismartcockpit.assistant.pipeline;

import com.example.aismartcockpit.assistant.model.ConversationTurn;
import com.example.aismartcockpit.assistant.model.InterpretationContext;
import com.example.aismartcockpit.common.context.CockpitRequestContext;
import com.example.aismartcockpit.memory.model.MemoryContext;
import tools.jackson.databind.JsonNode;

import java.util.List;

public record TurnExecutionContext(
		CockpitRequestContext requestContext,
		String sessionId,
		String userMessageId,
		String message,
		String idempotencyKey,
		boolean pendingExpired,
		boolean hasPendingAction,
		String pendingTool,
		JsonNode pendingParameters,
		List<ConversationTurn> recentMessages,
		int currentTemperature,
		MemoryContext memoryContext
) {

	public String userId() {
		return requestContext.userId();
	}

	public String vehicleId() {
		return requestContext.vehicleId();
	}

	public InterpretationContext toInterpretationContext() {
		return new InterpretationContext(
				message,
				currentTemperature,
				recentMessages,
				pendingTool,
				pendingParameters,
				memoryContext
		);
	}
}
