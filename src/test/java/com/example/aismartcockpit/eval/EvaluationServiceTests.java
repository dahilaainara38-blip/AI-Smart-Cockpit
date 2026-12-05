package com.example.aismartcockpit.eval;

import com.example.aismartcockpit.eval.model.EvalFaultConfig;
import com.example.aismartcockpit.eval.model.EvalTurnRequest;
import com.example.aismartcockpit.eval.repository.EvalTurnRepository;
import com.example.aismartcockpit.eval.service.EvaluationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.SqlConfig;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Sql(
		scripts = "/test-data-reset.sql",
		config = @SqlConfig(transactionMode = SqlConfig.TransactionMode.ISOLATED)
)
class EvaluationServiceTests {

	@Autowired
	private EvaluationService evaluationService;

	@Autowired
	private EvalTurnRepository evalTurnRepository;

	@Test
	void returnsOrderedToolCallsAndPersistsEvidence() {
		var response = evaluationService.handleTurn(new EvalTurnRequest(
				"把空调调到24度",
				"RUN-EVAL-BASIC",
				null,
				List.of(),
				null
		));

		assertThat(response.status()).isEqualTo("SUCCEEDED");
		assertThat(response.toolCalls()).hasSize(1);
		assertThat(response.toolCalls().get(0).name())
				.isEqualTo("set_climate_temperature");
		assertThat(response.toolCalls().get(0).status())
				.isEqualTo("SUCCEEDED");
		assertThat(response.toolCalls().get(0).commandId())
				.startsWith("CMD-");
		assertThat(response.llmCallCount()).isZero();
		assertThat(response.inputTokens()).isZero();
		assertThat(response.vehicle().stateVersion()).isEqualTo(2);
		assertThat(evalTurnRepository.findById(response.turnId())).isPresent();
	}

	@Test
	void toolFaultIsInjectedWithoutCrashingTheTurn() {
		var response = evaluationService.handleTurn(new EvalTurnRequest(
				"把空调调到24度",
				"RUN-EVAL-TOOL-FAULT",
				null,
				List.of(new EvalFaultConfig(
						"TOOL_ERROR",
						"set_climate_temperature"
				)),
				null
		));

		assertThat(response.status()).isEqualTo("FAILED");
		assertThat(response.faultsApplied()).hasSize(1);
		assertThat(response.toolCalls()).hasSize(1);
		assertThat(response.toolCalls().get(0).status()).isEqualTo("FAILED");
		assertThat(response.toolCalls().get(0).errorCode())
				.isEqualTo("TOOL_ERROR");
		assertThat(response.reply()).contains("失败");
	}

	@Test
	void crossDomainConditionRecordsReadAndWriteToolsInOrder() {
		var response = evaluationService.handleTurn(new EvalTurnRequest(
				"看看目的地天气，如果下雨就不放音乐了，空调开除湿",
				"RUN-EVAL-CROSS-DOMAIN",
				null,
				List.of(),
				null
		));

		assertThat(response.status()).isEqualTo("SUCCEEDED");
		assertThat(response.interpreter()).isEqualTo("DOMAIN_WORKFLOW");
		assertThat(response.llmCallCount()).isZero();
		assertThat(response.toolCalls()).extracting("name")
				.containsExactly(
						"get_weather",
						"set_media_playback",
						"set_climate_mode"
				);
		assertThat(response.toolCalls())
				.allMatch(call -> "SUCCEEDED".equals(call.status()));
		assertThat(response.cards()).extracting("type")
				.contains("WEATHER", "MUSIC");
		assertThat(response.vehicle().state().climate().mode())
				.isEqualTo("DRY");
	}

	@Test
	void llmTimeoutDoesNotAffectDeterministicFastControl() {
		var response = evaluationService.handleTurn(new EvalTurnRequest(
				"把空调调到24度",
				"RUN-EVAL-LLM-TIMEOUT",
				null,
				List.of(new EvalFaultConfig("LLM_TIMEOUT", null)),
				null
		));

		assertThat(response.status()).isEqualTo("SUCCEEDED");
		assertThat(response.interpreter()).isEqualTo("RULE_FAST");
		assertThat(response.toolCalls()).singleElement()
				.satisfies(call -> {
					assertThat(call.name())
							.isEqualTo("set_climate_temperature");
					assertThat(call.status()).isEqualTo("SUCCEEDED");
				});
		assertThat(response.vehicle().state().climate().temperature())
				.isEqualTo(24);
	}

	@Test
	void highFrequencyCommandUsesFastPathAndKeepsFollowUpMemory() {
		var command = evaluationService.handleTurn(new EvalTurnRequest(
				"把空调调到24度",
				"RUN-EVAL-FAST-PATH",
				null,
				List.of(new EvalFaultConfig("LLM_ERROR", null)),
				null
		));
		var followUp = evaluationService.handleTurn(new EvalTurnRequest(
				"刚才最后设置了什么",
				"RUN-EVAL-FAST-PATH",
				command.sessionId(),
				List.of(),
				null
		));

		assertThat(command.status()).isEqualTo("SUCCEEDED");
		assertThat(command.interpreter()).isEqualTo("RULE_FAST");
		assertThat(command.llmCallCount()).isZero();
		assertThat(command.inputTokens()).isZero();
		assertThat(command.toolCalls()).singleElement()
				.satisfies(call -> {
					assertThat(call.name())
							.isEqualTo("set_climate_temperature");
					assertThat(call.status()).isEqualTo("SUCCEEDED");
				});
		assertThat(followUp.status()).isEqualTo("SUCCEEDED");
		assertThat(followUp.interpreter()).isEqualTo("MEMORY_SERVICE");
		assertThat(followUp.llmCallCount()).isZero();
		assertThat(followUp.reply()).contains("空调温度设为24摄氏度");
	}

	@Test
	void aFailedCommandDoesNotPoisonTheNextEvaluationTurn() {
		var failed = evaluationService.handleTurn(new EvalTurnRequest(
				"把空调调到25度",
				"RUN-EVAL-FAILURE-RECOVERY",
				null,
				List.of(new EvalFaultConfig(
						"TOOL_ERROR",
						"set_climate_temperature"
				)),
				null
		));
		var recovered = evaluationService.handleTurn(new EvalTurnRequest(
				"打开座椅通风",
				"RUN-EVAL-FAILURE-RECOVERY",
				failed.sessionId(),
				List.of(),
				null
		));

		assertThat(failed.status()).isEqualTo("FAILED");
		assertThat(recovered.status()).isEqualTo("SUCCEEDED");
		assertThat(recovered.toolCalls()).singleElement()
				.satisfies(call -> {
					assertThat(call.name()).isEqualTo("set_seat_ventilation");
					assertThat(call.status()).isEqualTo("SUCCEEDED");
				});
	}
}
