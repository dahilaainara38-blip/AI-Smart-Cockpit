package com.example.aismartcockpit.assistant.model;

public record AgentIntent(
		AgentIntentType type,
		Integer targetTemperature,
		Integer relativeDelta
) {

	public static AgentIntent absoluteTemperature(int temperature) {
		return new AgentIntent(
				AgentIntentType.SET_CLIMATE_TEMPERATURE,
				temperature,
				null
		);
	}

	public static AgentIntent relativeTemperature(int delta) {
		return new AgentIntent(
				AgentIntentType.SET_CLIMATE_TEMPERATURE,
				null,
				delta
		);
	}

	public static AgentIntent proposeAbsoluteTemperature(int temperature) {
		return new AgentIntent(
				AgentIntentType.PROPOSE_CLIMATE_TEMPERATURE,
				temperature,
				null
		);
	}

	public static AgentIntent proposeRelativeTemperature(int delta) {
		return new AgentIntent(
				AgentIntentType.PROPOSE_CLIMATE_TEMPERATURE,
				null,
				delta
		);
	}

	public static AgentIntent unsupported() {
		return new AgentIntent(AgentIntentType.UNSUPPORTED, null, null);
	}
}
