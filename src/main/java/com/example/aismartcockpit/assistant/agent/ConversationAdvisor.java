package com.example.aismartcockpit.assistant.agent;

import com.example.aismartcockpit.assistant.model.InterpretationContext;

public interface ConversationAdvisor {

	String answer(InterpretationContext context);
}
