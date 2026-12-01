package com.example.aismartcockpit.assistant;

import com.example.aismartcockpit.assistant.model.AssistantTurnResponse;
import com.example.aismartcockpit.assistant.model.Confirmation;
import com.example.aismartcockpit.assistant.interpreter.ConfirmationInterpreter;
import com.example.aismartcockpit.assistant.repository.AssistantSessionContextRepository;
import com.example.aismartcockpit.assistant.service.AssistantService;
import com.example.aismartcockpit.command.model.CommandStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.SqlConfig;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
@Sql(
		scripts = "/test-data-reset.sql",
		config = @SqlConfig(transactionMode = SqlConfig.TransactionMode.ISOLATED)
)
class AssistantServiceTests {

	@Autowired
	private AssistantService assistantService;

	@Autowired
	private AssistantSessionContextRepository contextRepository;

	@Autowired
	private ConfirmationInterpreter confirmationInterpreter;

	@Test
	void naturalLanguageTemperatureRequestCallsVehicleTool() {
		AssistantTurnResponse response = assistantService.handleTurn(
				"把空调调到24度",
				null,
				"assistant-test-24"
		);

		assertThat(response.interpreter()).isEqualTo("RULE_BASED");
		assertThat(response.toolName()).isEqualTo("set_climate_temperature");
		assertThat(response.command()).isNotNull();
		assertThat(response.command().status()).isEqualTo(CommandStatus.SUCCEEDED);
		assertThat(response.command().state().climate().temperature()).isEqualTo(24);
		assertThat(response.reply()).contains("24");
	}

	@Test
	void singleSentenceExecutesMultipleVehicleToolsInOrder() {
		AssistantTurnResponse response = assistantService.handleTurn(
				"把空调调到24度并打开座椅通风",
				null,
				"multi-tool-plan"
		);

		assertThat(response.intent().actions()).hasSize(2);
		assertThat(response.commands()).hasSize(2);
		assertThat(response.commands())
				.allMatch(command -> command.status() == CommandStatus.SUCCEEDED);
		assertThat(response.commands().get(0).state().climate().temperature())
				.isEqualTo(24);
		assertThat(response.commands().get(1).state().seat().ventilation())
				.isEqualTo(1);
		assertThat(response.toolName()).isEqualTo("vehicle_workflow");
	}

	@Test
	void workflowControlsWindowsAndAmbientLight() {
		AssistantTurnResponse response = assistantService.handleTurn(
				"打开车窗并打开氛围灯",
				null,
				"window-ambient-plan"
		);

		assertThat(response.commands()).hasSize(2);
		assertThat(response.commands().get(0).state().windows().positions().values())
				.containsOnly(100);
		assertThat(response.commands().get(1).state().ambientLight().power())
				.isTrue();
	}

	@Test
	void doorUnlockAlwaysRequiresConfirmation() {
		AssistantTurnResponse proposal = assistantService.handleTurn(
				"解锁车门",
				null,
				null
		);

		assertThat(proposal.sessionState()).isEqualTo("AWAITING_CONFIRMATION");
		assertThat(proposal.command()).isNull();

		AssistantTurnResponse confirmed = assistantService.handleTurn(
				"可以",
				proposal.sessionId(),
				"door-unlock-confirmation"
		);

		assertThat(confirmed.command()).isNotNull();
		assertThat(confirmed.command().state().doors().locked()).isFalse();
	}

	@Test
	void unsupportedTextDoesNotCallVehicleTool() {
		AssistantTurnResponse response = assistantService.handleTurn(
				"今天天气怎么样",
				null,
				null
		);

		assertThat(response.toolName()).isNull();
		assertThat(response.command()).isNull();
		assertThat(response.reply()).contains("空调温度");
	}

	@Test
	void implicitComfortRequestWaitsForConfirmationBeforeChangingVehicle() {
		AssistantTurnResponse proposal = assistantService.handleTurn(
				"我有点热",
				null,
				null
		);

		assertThat(proposal.sessionState())
				.isEqualTo("AWAITING_CONFIRMATION");
		assertThat(proposal.command()).isNull();
		assertThat(proposal.reply()).contains("25");
		assertThat(contextRepository.findById(proposal.sessionId()))
				.get()
				.satisfies(context -> {
					assertThat(context.getPendingTool())
							.isEqualTo("vehicle_workflow");
					assertThat(context.getPendingParametersJson())
							.contains("\"tool\":\"set_climate_temperature\"")
							.contains("\"temperature\":25");
				});

		AssistantTurnResponse confirmed = assistantService.handleTurn(
				"可以",
				proposal.sessionId(),
				"confirm-comfort-request"
		);

		assertThat(confirmed.interpreter()).isEqualTo("CONFIRMATION");
		assertThat(confirmed.sessionState()).isEqualTo("IDLE");
		assertThat(confirmed.command()).isNotNull();
		assertThat(confirmed.command().state().climate().temperature())
				.isEqualTo(25);
	}

	@Test
	void noConfirmationCancelsPendingActionWithoutCreatingCommand() {
		AssistantTurnResponse proposal = assistantService.handleTurn(
				"我有点热",
				null,
				null
		);
		AssistantTurnResponse cancelled = assistantService.handleTurn(
				"不用",
				proposal.sessionId(),
				null
		);

		assertThat(cancelled.interpreter()).isEqualTo("CONFIRMATION");
		assertThat(cancelled.sessionState()).isEqualTo("IDLE");
		assertThat(cancelled.command()).isNull();
		assertThat(cancelled.reply()).contains("取消");
	}

	@Test
	void secondConfirmationCannotExecuteTheSamePendingActionTwice() {
		AssistantTurnResponse proposal = assistantService.handleTurn(
				"我有点热",
				null,
				null
		);
		AssistantTurnResponse first = assistantService.handleTurn(
				"可以",
				proposal.sessionId(),
				"one-time-confirmation"
		);
		AssistantTurnResponse second = assistantService.handleTurn(
				"可以",
				proposal.sessionId(),
				"duplicate-confirmation"
		);

		assertThat(first.command()).isNotNull();
		assertThat(second.command()).isNull();
		assertThat(second.reply()).contains("没有等待确认");
	}

	@Test
	void sessionsKeepTheirOwnPendingActions() {
		AssistantTurnResponse firstSession = assistantService.handleTurn(
				"我有点热",
				null,
				null
		);
		AssistantTurnResponse secondSession = assistantService.handleTurn(
				"我有点冷",
				null,
				null
		);

		assistantService.handleTurn("可以", firstSession.sessionId(), null);

		assertThat(contextRepository.findById(secondSession.sessionId()))
				.get()
				.satisfies(context -> {
					assertThat(context.getState().name())
							.isEqualTo("AWAITING_CONFIRMATION");
					assertThat(context.getPendingParametersJson())
							.contains("\"temperature\":27");
				});
	}

	@Test
	void confirmationWordsAreResolvedDeterministically() {
		assertThat(confirmationInterpreter.interpret("好的"))
				.isEqualTo(Confirmation.YES);
		assertThat(confirmationInterpreter.interpret("算了"))
				.isEqualTo(Confirmation.NO);
		assertThat(confirmationInterpreter.interpret("有点热"))
				.isEqualTo(Confirmation.OTHER);
	}

	@Test
	void expiredPendingActionCannotBeConfirmed() {
		AssistantTurnResponse proposal = assistantService.handleTurn(
				"我有点热",
				null,
				null
		);
		var context = contextRepository.findById(proposal.sessionId()).orElseThrow();
		context.awaitConfirmation(
				"set_climate_temperature",
				"{\"temperature\":25}",
				LocalDateTime.now().minusSeconds(1)
		);
		contextRepository.saveAndFlush(context);

		AssistantTurnResponse response = assistantService.handleTurn(
				"可以",
				proposal.sessionId(),
				null
		);

		assertThat(response.command()).isNull();
		assertThat(response.sessionState()).isEqualTo("IDLE");
		assertThat(response.reply()).contains("过期");
	}
}
