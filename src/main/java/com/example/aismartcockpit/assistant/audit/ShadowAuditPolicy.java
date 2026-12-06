package com.example.aismartcockpit.assistant.audit;

import com.example.aismartcockpit.assistant.model.AgentAction;
import com.example.aismartcockpit.assistant.model.AssistantTurnResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

@Component
public class ShadowAuditPolicy {

	private static final Set<String> HIGH_RISK_TOOLS = Set.of(
			"set_door_lock",
			"set_window_position"
	);

	private final boolean enabled;
	private final double sampleRate;
	private final boolean skipRuleFast;

	public ShadowAuditPolicy(
			@Value("${assistant.shadow-audit.enabled:true}") boolean enabled,
			@Value("${assistant.shadow-audit.sample-rate:1.0}") double sampleRate,
			@Value("${assistant.shadow-audit.skip-rule-fast:true}")
			boolean skipRuleFast
	) {
		this.enabled = enabled;
		this.sampleRate = Math.max(0.0, Math.min(1.0, sampleRate));
		this.skipRuleFast = skipRuleFast;
	}

	public boolean shouldAudit(AssistantTurnResponse response) {
		if (!enabled || sampleRate <= 0) {
			return false;
		}
		if (skipRuleFast && "RULE_FAST".equals(response.interpreter())) {
			return false;
		}
		return sampleRate >= 1.0
				|| ThreadLocalRandom.current().nextDouble() < sampleRate;
	}

	public String classifyRisk(AssistantTurnResponse response) {
		if (response.intent().actions().stream()
				.map(AgentAction::tool)
				.anyMatch(HIGH_RISK_TOOLS::contains)) {
			return "HIGH";
		}
		if (response.intent().actions().stream()
				.map(AgentAction::tool)
				.anyMatch(tool -> tool.startsWith("set_"))) {
			return "MEDIUM";
		}
		return "LOW";
	}
}
