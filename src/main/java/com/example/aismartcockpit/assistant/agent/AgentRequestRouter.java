package com.example.aismartcockpit.assistant.agent;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.List;

@Component
public class AgentRequestRouter {

	private static final List<String> DYNAMIC_MARKERS = List.of(
			"检查车况",
			"检查车辆",
			"帮我看看",
			"看看怎么调整",
			"根据当前",
			"准备舒适",
			"调整好车内环境",
			"环境怎么样"
	);

	public boolean requiresDynamicInspection(String message) {
		String normalized = Normalizer.normalize(message, Normalizer.Form.NFKC)
				.replaceAll("\\s+", "");
		return DYNAMIC_MARKERS.stream().anyMatch(normalized::contains);
	}
}
