package com.example.aismartcockpit.eval.trace;

import com.example.aismartcockpit.eval.model.EvalMessage;
import com.example.aismartcockpit.eval.model.EvalModelCall;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class TraceCapturingAdvisor implements CallAdvisor {

	@Override
	public ChatClientResponse adviseCall(
			ChatClientRequest request,
			CallAdvisorChain chain
	) {
		EvalTraceContext.TraceState trace = EvalTraceContext.current();
		if (trace == null) {
			return chain.nextCall(request);
		}

		int callIndex = trace.modelCalls().size() + 1;
		List<EvalMessage> messages = request.prompt()
				.getInstructions()
				.stream()
				.map(message -> new EvalMessage(
						message.getMessageType().getValue(),
						message.getText()
				))
				.toList();
		long started = System.nanoTime();
		try {
			ChatClientResponse response = chain.nextCall(request);
			ChatResponse chatResponse = response.chatResponse();
			Usage usage = chatResponse == null
					? null
					: chatResponse.getMetadata().getUsage();
			EvalTraceContext.recordModelCall(new EvalModelCall(
					callIndex,
					chatResponse == null
							? ""
							: chatResponse.getMetadata().getModel(),
					messages,
					usage == null ? 0 : nullToZero(usage.getPromptTokens()),
					usage == null ? 0 : nullToZero(usage.getCompletionTokens()),
					"SUCCEEDED",
					null,
					elapsedMillis(started)
			));
			return response;
		}
		catch (RuntimeException exception) {
			EvalTraceContext.recordModelCall(new EvalModelCall(
					callIndex,
					"",
					messages,
					0,
					0,
					"FAILED",
					exception.getClass().getSimpleName(),
					elapsedMillis(started)
			));
			throw exception;
		}
	}

	@Override
	public String getName() {
		return "Evaluation Trace Advisor";
	}

	@Override
	public int getOrder() {
		return ToolCallingAdvisor.DEFAULT_ORDER + 10;
	}

	private int nullToZero(Integer value) {
		return value == null ? 0 : value;
	}

	private long elapsedMillis(long started) {
		return (System.nanoTime() - started) / 1_000_000;
	}

	public static final class InjectedLlmException extends RuntimeException {

		public InjectedLlmException(String faultType) {
			super("evaluation fault injected: " + faultType);
		}
	}

	public static String recordInjectedCall(
			String systemPrompt,
			String userPrompt
	) {
		String fault = EvalTraceContext.consumeLlmFault();
		if (fault == null) {
			return null;
		}
		EvalTraceContext.TraceState trace = EvalTraceContext.current();
		if (trace != null) {
			EvalTraceContext.recordModelCall(new EvalModelCall(
					trace.modelCalls().size() + 1,
					"INJECTED",
					List.of(
							new EvalMessage("system", systemPrompt),
							new EvalMessage("user", userPrompt)
					),
					0,
					0,
					"FAILED",
					fault,
					0
			));
		}
		return fault;
	}
}
