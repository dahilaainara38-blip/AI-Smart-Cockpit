package com.example.aismartcockpit.assistant.pipeline;

import com.example.aismartcockpit.assistant.agent.AgentRequestRouter;
import com.example.aismartcockpit.assistant.interpreter.RuleBasedIntentInterpreter;
import com.example.aismartcockpit.assistant.model.AgentAction;
import com.example.aismartcockpit.assistant.model.AgentIntent;
import com.example.aismartcockpit.assistant.model.AgentIntentType;
import com.example.aismartcockpit.assistant.model.InterpretationResult;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.text.Normalizer;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

@Component
@Order(50)
public class FastVehicleTurnHandler implements TurnHandler {

	private static final String AIR_CARE_TOOL = "set_air_care_mode";
	private static final Pattern DRY_THROAT = Pattern.compile(
			".*(?:嗓子|喉咙).{0,8}干.*"
	);
	private static final Pattern STUFFY_CABIN = Pattern.compile(
			".*(?:有点闷|太闷|空气不流通).*"
	);
	private static final List<String> HIGH_FREQ_KEYWORDS = List.of(
			"空调",
			"温度",
			"再高",
			"再低",
			"风速",
			"风量",
			"座椅通风",
			"车窗",
			"氛围灯",
			"音量",
			"静音",
			"车门",
			"锁车",
			"解锁",
			"除湿",
			"制冷",
			"制热",
			"加湿",
			"净化"
	);

	private final RuleBasedIntentInterpreter interpreter;
	private final AgentRequestRouter requestRouter;
	private final ObjectMapper objectMapper;

	public FastVehicleTurnHandler(
			RuleBasedIntentInterpreter interpreter,
			AgentRequestRouter requestRouter,
			ObjectMapper objectMapper
	) {
		this.interpreter = interpreter;
		this.requestRouter = requestRouter;
		this.objectMapper = objectMapper;
	}

	@Override
	public Optional<TurnPlan> handle(TurnExecutionContext context) {
		String normalized = normalize(context.message());
		if (DRY_THROAT.matcher(normalized).matches()) {
			List<AgentAction> actions = List.of(new AgentAction(
					AIR_CARE_TOOL,
					objectMapper.createObjectNode()
							.put("mode", "HUMIDIFY")
							.put("humidity", 55)
							.put("ionizer", false)
			));
			return Optional.of(TurnPlan.propose(
					"RULE_BASED",
					AgentIntent.proposeActions(actions),
					actions
			));
		}
		if (STUFFY_CABIN.matcher(normalized).matches()) {
			List<AgentAction> actions = List.of(new AgentAction(
					"set_climate_mode",
					objectMapper.createObjectNode().put("mode", "FAN")
			));
			return Optional.of(TurnPlan.propose(
					"RULE_BASED",
					AgentIntent.proposeActions(actions),
					actions
			));
		}
		if (requestRouter.requiresDynamicInspection(context.message())
				|| !looksLikeHighFrequencyVehicleCommand(normalized)) {
			return Optional.empty();
		}

		InterpretationResult candidate =
				interpreter.interpret(context.toInterpretationContext());
		AgentIntent intent = candidate.intent();
		if (intent.type() == AgentIntentType.UNSUPPORTED
				|| intent.actions().isEmpty()) {
			return Optional.empty();
		}
		if (intent.type() == AgentIntentType.PROPOSE_VEHICLE_ACTIONS) {
			return Optional.of(TurnPlan.propose("RULE_FAST", intent, intent.actions()));
		}
		return Optional.of(TurnPlan.execute(
				"RULE_FAST",
				intent,
				intent.actions(),
				null,
				null,
				List.of()
		));
	}

	private boolean looksLikeHighFrequencyVehicleCommand(String normalized) {
		return HIGH_FREQ_KEYWORDS.stream().anyMatch(normalized::contains);
	}

	private String normalize(String message) {
		return Normalizer.normalize(message, Normalizer.Form.NFKC)
				.replaceAll("\\s+", "");
	}
}
