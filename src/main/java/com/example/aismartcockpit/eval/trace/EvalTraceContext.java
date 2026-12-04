package com.example.aismartcockpit.eval.trace;

import com.example.aismartcockpit.eval.model.EvalFaultConfig;
import com.example.aismartcockpit.eval.model.EvalModelCall;
import com.example.aismartcockpit.eval.model.EvalToolCall;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class EvalTraceContext {

	private static final ThreadLocal<TraceState> CURRENT = new ThreadLocal<>();
	private static final Set<String> SUPPORTED_LLM_FAULTS = Set.of(
			"LLM_TIMEOUT",
			"LLM_ERROR"
	);
	private static final Set<String> SUPPORTED_TOOL_FAULTS = Set.of(
			"TOOL_ERROR",
			"TOOL_TIMEOUT"
	);

	private EvalTraceContext() {
	}

	public static void start(
			String runId,
			String sessionId,
			List<EvalFaultConfig> faults
	) {
		CURRENT.set(new TraceState(
				runId,
				sessionId,
				faults == null ? List.of() : List.copyOf(faults)
		));
	}

	public static TraceState current() {
		return CURRENT.get();
	}

	public static void updateSessionId(String sessionId) {
		TraceState state = CURRENT.get();
		if (state != null) {
			state.sessionId = sessionId;
		}
	}

	public static void recordModelCall(EvalModelCall call) {
		TraceState state = CURRENT.get();
		if (state != null) {
			state.modelCalls.add(call);
		}
	}

	public static void recordToolCall(EvalToolCall call) {
		TraceState state = CURRENT.get();
		if (state != null) {
			state.toolCalls.add(call);
		}
	}

	public static String consumeLlmFault() {
		TraceState state = CURRENT.get();
		if (state == null) {
			return null;
		}
		synchronized (state) {
			for (int index = 0; index < state.faults.size(); index++) {
				EvalFaultConfig fault = state.faults.get(index);
				if (SUPPORTED_LLM_FAULTS.contains(fault.type())) {
					state.faults.remove(index);
					state.lastInjectedLlmFault = fault.type();
					return fault.type();
				}
			}
		}
		return null;
	}

	public static String lastInjectedLlmFault() {
		TraceState state = CURRENT.get();
		return state == null ? null : state.lastInjectedLlmFault;
	}

	public static String consumeToolFault(String toolName) {
		TraceState state = CURRENT.get();
		if (state == null || toolName == null) {
			return null;
		}
		synchronized (state) {
			for (int index = 0; index < state.faults.size(); index++) {
				EvalFaultConfig fault = state.faults.get(index);
				if (SUPPORTED_TOOL_FAULTS.contains(fault.type())
						&& toolName.equals(fault.tool())) {
					state.faults.remove(index);
					return fault.type();
				}
			}
		}
		return null;
	}

	public static void clear() {
		CURRENT.remove();
	}

	public static final class TraceState {

		private final String runId;
		private String sessionId;
		private final List<EvalFaultConfig> faults;
		private final List<EvalModelCall> modelCalls = new ArrayList<>();
		private final List<EvalToolCall> toolCalls = new ArrayList<>();
		private String lastInjectedLlmFault;

		private TraceState(
				String runId,
				String sessionId,
				List<EvalFaultConfig> faults
		) {
			this.runId = runId;
			this.sessionId = sessionId;
			this.faults = new ArrayList<>(faults);
		}

		public String runId() {
			return runId;
		}

		public String sessionId() {
			return sessionId;
		}

		public List<EvalFaultConfig> configuredFaults() {
			synchronized (this) {
				return List.copyOf(faults);
			}
		}

		public List<EvalModelCall> modelCalls() {
			synchronized (this) {
				return List.copyOf(modelCalls);
			}
		}

		public List<EvalToolCall> toolCalls() {
			synchronized (this) {
				return List.copyOf(toolCalls);
			}
		}
	}
}
