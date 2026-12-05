package com.example.aismartcockpit.assistant.model;

import java.util.List;

public record AgentIntent(
		AgentIntentType type,
		Integer targetTemperature,
		Integer relativeDelta,
		List<AgentAction> actions
) {

	public static AgentIntent absoluteTemperature(int temperature) {
		return new AgentIntent(
				AgentIntentType.SET_CLIMATE_TEMPERATURE,
				temperature,
				null,
				List.of()
		);
	}

	public static AgentIntent relativeTemperature(int delta) {
		return new AgentIntent(
				AgentIntentType.SET_CLIMATE_TEMPERATURE,
				null,
				delta,
				List.of()
		);
	}

	public static AgentIntent proposeAbsoluteTemperature(int temperature) {
		return new AgentIntent(
				AgentIntentType.PROPOSE_CLIMATE_TEMPERATURE,
				temperature,
				null,
				List.of()
		);
	}

	public static AgentIntent proposeRelativeTemperature(int delta) {
		return new AgentIntent(
				AgentIntentType.PROPOSE_CLIMATE_TEMPERATURE,
				null,
				delta,
				List.of()
		);
	}

	public static AgentIntent executeActions(List<AgentAction> actions) {
		return new AgentIntent(
				AgentIntentType.EXECUTE_VEHICLE_ACTIONS,
				null,
				null,
				List.copyOf(actions)
		);
	}

	public static AgentIntent proposeActions(List<AgentAction> actions) {
		return new AgentIntent(
				AgentIntentType.PROPOSE_VEHICLE_ACTIONS,
				null,
				null,
				List.copyOf(actions)
		);
	}

	public static AgentIntent domainQuery() {
		return new AgentIntent(
				AgentIntentType.DOMAIN_QUERY,
				null,
				null,
				List.of()
		);
	}

	public static AgentIntent memoryOperation() {
		return new AgentIntent(
				AgentIntentType.MEMORY_OPERATION,
				null,
				null,
				List.of()
		);
	}

	public static AgentIntent conversation() {
		return new AgentIntent(
				AgentIntentType.CONVERSATION,
				null,
				null,
				List.of()
		);
	}

	public static AgentIntent unsupported() {
		return new AgentIntent(
				AgentIntentType.UNSUPPORTED,
				null,
				null,
				List.of()
		);
	}
}
