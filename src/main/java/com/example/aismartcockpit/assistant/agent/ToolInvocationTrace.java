package com.example.aismartcockpit.assistant.agent;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class ToolInvocationTrace {

	private final List<String> toolNames = new CopyOnWriteArrayList<>();

	public void record(String toolName) {
		toolNames.add(toolName);
	}

	public List<String> toolNames() {
		return List.copyOf(toolNames);
	}

	public boolean hasToolCalls() {
		return !toolNames.isEmpty();
	}
}
