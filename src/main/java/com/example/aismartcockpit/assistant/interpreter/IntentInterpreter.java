package com.example.aismartcockpit.assistant.interpreter;

import com.example.aismartcockpit.assistant.model.AgentIntent;

public interface IntentInterpreter {

	AgentIntent interpret(String message);

	String sourceName();
}
