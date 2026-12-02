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
}
