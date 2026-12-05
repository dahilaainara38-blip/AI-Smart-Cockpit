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
	private static final List<String> CONVERSATION_MARKERS = List.of(
			"建议",
			"怎么办",
			"该怎么做",
			"应该怎么",
			"如何调整",
			"如何设置",
			"你觉得",
			"推荐",
			"根据这个",
			"根据刚才",
			"你是谁",
			"介绍一下你",
			"你的角色",
			"你的语气",
			"陪你聊"
	);

	public boolean requiresDynamicInspection(String message) {
		String normalized = Normalizer.normalize(message, Normalizer.Form.NFKC)
				.replaceAll("\\s+", "");
		return DYNAMIC_MARKERS.stream().anyMatch(normalized::contains);
	}

	public boolean prefersConversationalModel(String message) {
		String normalized = normalize(message);
		return CONVERSATION_MARKERS.stream().anyMatch(normalized::contains);
	}

	private String normalize(String message) {
		return Normalizer.normalize(message, Normalizer.Form.NFKC)
				.replaceAll("\\s+", "");
	}
}
