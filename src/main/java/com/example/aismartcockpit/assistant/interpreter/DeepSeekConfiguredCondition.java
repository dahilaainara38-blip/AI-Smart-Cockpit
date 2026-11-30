package com.example.aismartcockpit.assistant.interpreter;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.util.StringUtils;

public class DeepSeekConfiguredCondition implements Condition {

	@Override
	public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
		String provider = context.getEnvironment().getProperty("LLM_PROVIDER");
		String apiKey = context.getEnvironment().getProperty("LLM_API_KEY");
		String enabledModel = context.getEnvironment()
				.getProperty("SPRING_AI_CHAT_MODEL");
		return "deepseek".equalsIgnoreCase(provider)
				&& "deepseek".equalsIgnoreCase(enabledModel)
				&& StringUtils.hasText(apiKey);
	}
}
