package com.example.aismartcockpit.assistant.interpreter;

import com.example.aismartcockpit.assistant.model.AgentIntent;
import com.example.aismartcockpit.assistant.model.InterpretationResult;
import com.example.aismartcockpit.assistant.model.InterpretationContext;

public interface IntentInterpreter {

	InterpretationResult interpret(InterpretationContext context);
}
