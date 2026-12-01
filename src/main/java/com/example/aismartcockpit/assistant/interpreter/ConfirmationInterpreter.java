package com.example.aismartcockpit.assistant.interpreter;

import com.example.aismartcockpit.assistant.model.Confirmation;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.Set;

@Component
public class ConfirmationInterpreter {

	private static final Set<String> YES = Set.of(
			"可以",
			"好的",
			"好",
			"确认",
			"执行",
			"执行吧",
			"是的",
			"行"
	);

	private static final Set<String> NO = Set.of(
			"不用",
			"不要",
			"取消",
			"算了",
			"不",
			"先不要"
	);

	public Confirmation interpret(String message) {
		String normalized = Normalizer.normalize(message, Normalizer.Form.NFKC)
				.replaceAll("[\\s，。！？,.!?]", "");

		if (YES.contains(normalized)) {
			return Confirmation.YES;
		}
		if (NO.contains(normalized)) {
			return Confirmation.NO;
		}
		return Confirmation.OTHER;
	}
}
