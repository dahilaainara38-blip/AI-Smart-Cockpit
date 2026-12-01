package com.example.aismartcockpit.assistant.interpreter;

import com.example.aismartcockpit.assistant.model.AgentIntent;
import com.example.aismartcockpit.assistant.model.InterpretationContext;
import com.example.aismartcockpit.assistant.model.InterpretationResult;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class RuleBasedIntentInterpreter implements IntentInterpreter {

	private static final Pattern ABSOLUTE_TEMPERATURE = Pattern.compile(
			"(?:空调|温度)?.{0,8}?(\\d{1,2})\\s*(?:度|℃)"
	);

	@Override
	public InterpretationResult interpret(InterpretationContext context) {
		String normalized = Normalizer.normalize(context.message(), Normalizer.Form.NFKC)
				.replaceAll("\\s+", "");

		Matcher matcher = ABSOLUTE_TEMPERATURE.matcher(normalized);
		if (matcher.find()) {
			return result(AgentIntent.absoluteTemperature(
					Integer.parseInt(matcher.group(1)))
			);
		}
		if (normalized.contains("调低") || normalized.contains("降低")) {
			return result(AgentIntent.relativeTemperature(-1));
		}
		if (normalized.contains("调高") || normalized.contains("升高")) {
			return result(AgentIntent.relativeTemperature(1));
		}
		if (normalized.contains("有点热") || normalized.contains("太热")) {
			return result(AgentIntent.proposeRelativeTemperature(-1));
		}
		if (normalized.contains("有点冷") || normalized.contains("太冷")) {
			return result(AgentIntent.proposeRelativeTemperature(1));
		}
		return result(AgentIntent.unsupported());
	}

	private InterpretationResult result(AgentIntent intent) {
		return new InterpretationResult(intent, "RULE_BASED");
	}
}
