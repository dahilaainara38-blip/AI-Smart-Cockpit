package com.example.aismartcockpit.assistant.interpreter;

import com.example.aismartcockpit.assistant.model.AgentIntent;
import com.example.aismartcockpit.assistant.model.InterpretationResult;

public interface IntentInterpreter {

	InterpretationResult interpret(String message);
}
