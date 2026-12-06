package com.example.aismartcockpit.assistant;

import com.example.aismartcockpit.assistant.model.AssistantTurnResponse;
import com.example.aismartcockpit.assistant.model.Confirmation;
import com.example.aismartcockpit.assistant.agent.ConversationAdvisor;
import com.example.aismartcockpit.assistant.interpreter.ConfirmationInterpreter;
import com.example.aismartcockpit.assistant.model.AgentIntentType;
import com.example.aismartcockpit.assistant.repository.AssistantSessionContextRepository;
import com.example.aismartcockpit.assistant.service.AssistantService;
import com.example.aismartcockpit.command.model.CommandStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.SqlConfig;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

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

	@MockitoBean
	private ConversationAdvisor conversationAdvisor;

	@Test
	void naturalLanguageTemperatureRequestCallsVehicleTool() {
		AssistantTurnResponse response = assistantService.handleTurn(
				"把空调调到24度",
				null,
				"assistant-test-24"
		);

		assertThat(response.interpreter()).isEqualTo("RULE_FAST");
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
	void weatherQuestionReturnsDomainCardWithoutVehicleCommand() {
		AssistantTurnResponse response = assistantService.handleTurn(
				"今天天气怎么样",
				null,
				null
		);

		assertThat(response.toolName()).isNull();
		assertThat(response.command()).isNull();
		assertThat(response.interpreter()).isEqualTo("DOMAIN_WORKFLOW");
		assertThat(response.reply()).contains("上海");
		assertThat(response.cards()).singleElement()
				.satisfies(card -> {
					assertThat(card.type()).isEqualTo("WEATHER");
					assertThat(card.status()).isEqualTo("RAIN");
					assertThat(card.title()).contains("今天");
				});
	}

	@Test
	void rainQuestionWithoutWeatherKeywordStillReturnsWeatherCard() {
		AssistantTurnResponse response = assistantService.handleTurn(
				"北京明天下雨吗",
				null,
				"rain-question"
		);

		assertThat(response.interpreter()).isEqualTo("DOMAIN_WORKFLOW");
		assertThat(response.toolName()).isNull();
		assertThat(response.command()).isNull();
		assertThat(response.cards()).extracting("type")
				.containsExactly("WEATHER");
		assertThat(response.reply()).contains("北京");
	}

	@Test
	void contextualWeatherAdviceUsesDeepSeekBeforeDomainWorkflow() {
		when(conversationAdvisor.answer(any()))
				.thenReturn("明天下雨，建议带伞，并在上车后考虑开启空调除湿。");

		AssistantTurnResponse response = assistantService.handleTurn(
				"根据这个天气，你有什么建议？",
				null,
				"weather-advice"
		);

		assertThat(response.interpreter())
				.isEqualTo("DEEPSEEK_CONVERSATION");
		assertThat(response.intent().type())
				.isEqualTo(AgentIntentType.CONVERSATION);
		assertThat(response.reply()).contains("带伞", "除湿");
		assertThat(response.command()).isNull();
		assertThat(response.cards()).isEmpty();
	}

	@Test
	void unsupportedNaturalLanguageFallsBackToDeepSeekConversation() {
		when(conversationAdvisor.answer(any()))
				.thenReturn("你好，我是小舱。今天想先调整车内环境，还是查询出行信息？");

		AssistantTurnResponse response = assistantService.handleTurn(
				"你好。",
				null,
				"greeting-conversation"
		);

		assertThat(response.interpreter()).isEqualTo("DEEPSEEK_CONVERSATION");
		assertThat(response.intent().type()).isEqualTo(AgentIntentType.CONVERSATION);
		assertThat(response.reply()).contains("小舱");
		assertThat(response.commands()).isEmpty();
	}

	@Test
	void volumeRequestUpdatesAuditedVehicleState() {
		AssistantTurnResponse response = assistantService.handleTurn(
				"把音量调到30",
				null,
				"volume-30"
		);

		assertThat(response.toolName()).isEqualTo("set_volume");
		assertThat(response.command()).isNotNull();
		assertThat(response.command().status())
				.isEqualTo(CommandStatus.SUCCEEDED);
		assertThat(response.command().state().audio().volume()).isEqualTo(30);
		assertThat(response.command().state().audio().muted()).isFalse();
	}

	@Test
	void rainConditionPausesMusicAndSwitchesClimateToDry() {
		AssistantTurnResponse response = assistantService.handleTurn(
				"看看目的地天气，如果下雨就不放音乐了，空调开除湿",
				null,
				"rain-condition"
		);

		assertThat(response.interpreter()).isEqualTo("DOMAIN_WORKFLOW");
		assertThat(response.reply()).contains("除湿模式");
		assertThat(response.spokenText()).contains("气温16到22摄氏度");
		assertThat(response.cards()).extracting("type")
				.contains("WEATHER", "MUSIC");
		assertThat(response.intent().actions())
				.extracting("tool")
				.containsExactly("set_media_playback", "set_climate_mode");
		assertThat(response.commands()).hasSize(2);
		assertThat(response.commands().get(0).state().audio().playing()).isFalse();
		assertThat(response.commands().get(1).state().climate().mode())
				.isEqualTo("DRY");
	}

	@Test
	void conditionalThenBranchDoesNotExecuteElseActions() {
		AssistantTurnResponse response = assistantService.handleTurn(
				"北京天气，如果不下雨就放音乐，否则打开氛围灯",
				null,
				"conditional-then-only"
		);

		assertThat(response.intent().actions())
				.extracting("tool")
				.containsExactly("set_media_playback");
		assertThat(response.commands()).hasSize(1);
		assertThat(response.commands().getFirst().state().audio().playing())
				.isTrue();
		assertThat(response.commands().getFirst().state().ambientLight().power())
				.isFalse();
	}

	@Test
	void conditionalElseBranchControlsAmbientLight() {
		AssistantTurnResponse response = assistantService.handleTurn(
				"北京天气，如果下雨就放音乐，否则打开氛围灯",
				null,
				"conditional-else-ambient"
		);

		assertThat(response.intent().actions())
				.extracting("tool")
				.containsExactly("set_ambient_light");
		assertThat(response.commands()).hasSize(1);
		assertThat(response.commands().getFirst().state().ambientLight().power())
				.isTrue();
	}

	@Test
	void specificSongRequestPlaysSelectedMockTrack() {
		AssistantTurnResponse response = assistantService.handleTurn(
				"播放晴天",
				null,
				"play-sunny-day"
		);

		assertThat(response.interpreter()).isEqualTo("DOMAIN_WORKFLOW");
		assertThat(response.command()).isNotNull();
		assertThat(response.command().status())
				.isEqualTo(CommandStatus.SUCCEEDED);
		assertThat(response.command().state().audio().track())
				.isEqualTo("晴天");
		assertThat(response.cards()).extracting("type")
				.containsExactly("MUSIC");
	}

	@Test
	void singleWindowAndColorRequestsReachTheirSelectedTargets() {
		AssistantTurnResponse window = assistantService.handleTurn(
				"只打开左前车窗",
				null,
				"single-front-left-window"
		);
		AssistantTurnResponse color = assistantService.handleTurn(
				"把氛围灯调成蓝色",
				window.sessionId(),
				"ambient-blue"
		);

		assertThat(window.command().state().windows().positions())
				.containsEntry("FRONT_LEFT", 100)
				.containsEntry("FRONT_RIGHT", 0)
				.containsEntry("REAR_LEFT", 0)
				.containsEntry("REAR_RIGHT", 0);
		assertThat(color.command().state().ambientLight().power()).isTrue();
		assertThat(color.command().state().ambientLight().color())
				.isEqualTo("#4A90E2");
	}

	@Test
	void musicRequestUsesMockTrackAndReturnsCard() {
		AssistantTurnResponse response = assistantService.handleTurn(
				"播放音乐",
				null,
				"play-music"
		);

		assertThat(response.toolName()).isEqualTo("set_media_playback");
		assertThat(response.command()).isNotNull();
		assertThat(response.command().state().audio().playing()).isTrue();
		assertThat(response.command().state().audio().track())
				.isEqualTo("城市夜航");
		assertThat(response.cards()).extracting("type")
				.containsExactly("MUSIC");
	}

	@Test
	void restaurantRequestReturnsMockRecommendationCard() {
		AssistantTurnResponse response = assistantService.handleTurn(
				"帮我找附近的餐厅",
				null,
				null
		);

		assertThat(response.command()).isNull();
		assertThat(response.interpreter()).isEqualTo("DOMAIN_WORKFLOW");
		assertThat(response.cards()).singleElement()
				.satisfies(card -> {
					assertThat(card.type()).isEqualTo("RESTAURANTS");
					assertThat(card.items()).hasSize(3);
				});
	}

	@Test
	void fanLevelRequestUpdatesClimateState() {
		AssistantTurnResponse response = assistantService.handleTurn(
				"把风速调到3档",
				null,
				"fan-level-three"
		);

		assertThat(response.toolName())
				.isEqualTo("set_climate_fan_level");
		assertThat(response.command()).isNotNull();
		assertThat(response.command().status())
				.isEqualTo(CommandStatus.SUCCEEDED);
		assertThat(response.command().state().climate().fanLevel())
				.isEqualTo(3);
	}

	@Test
	@Transactional(propagation = Propagation.NOT_SUPPORTED)
	void nextSingerSwitchesAwayFromCurrentArtist() {
		AssistantTurnResponse first = assistantService.handleTurn(
				"播放音乐",
				null,
				"music-first"
		);
		String firstArtist = first.command().state().audio().artist();

		AssistantTurnResponse switched = assistantService.handleTurn(
				"换一个歌手",
				first.sessionId(),
				"music-next-artist"
		);

		assertThat(switched.interpreter()).isEqualTo("DOMAIN_WORKFLOW");
		assertThat(switched.command()).isNotNull();
		assertThat(switched.command().status())
				.isEqualTo(CommandStatus.SUCCEEDED);
		assertThat(switched.command().state().audio().playing()).isTrue();
		assertThat(switched.command().state().audio().artist())
				.isNotEqualTo(firstArtist);
		assertThat(switched.cards()).extracting("type")
				.containsExactly("MUSIC");
	}

	@Test
	void dryThroatRequiresConfirmationBeforeHumidifying() {
		AssistantTurnResponse proposed = assistantService.handleTurn(
				"我嗓子有点干",
				null,
				null
		);

		assertThat(proposed.sessionState())
				.isEqualTo("AWAITING_CONFIRMATION");
		assertThat(proposed.command()).isNull();
		assertThat(proposed.reply()).contains("加湿");

		AssistantTurnResponse confirmed = assistantService.handleTurn(
				"可以",
				proposed.sessionId(),
				"humidify-confirmation"
		);

		assertThat(confirmed.command()).isNotNull();
		assertThat(confirmed.command().status())
				.isEqualTo(CommandStatus.SUCCEEDED);
		assertThat(confirmed.command().state().airCare().mode())
				.isEqualTo("HUMIDIFY");
		assertThat(confirmed.command().state().airCare().humidity())
				.isEqualTo(55);
	}

	@Test
	void stuffyCabinRequiresConfirmationBeforeFanMode() {
		AssistantTurnResponse proposed = assistantService.handleTurn(
				"我有点闷",
				null,
				null
		);

		assertThat(proposed.sessionState())
				.isEqualTo("AWAITING_CONFIRMATION");
		assertThat(proposed.command()).isNull();
		assertThat(proposed.reply()).contains("送风");

		AssistantTurnResponse confirmed = assistantService.handleTurn(
				"可以",
				proposed.sessionId(),
				"fan-mode-confirmation"
		);

		assertThat(confirmed.command()).isNotNull();
		assertThat(confirmed.command().state().climate().mode())
				.isEqualTo("FAN");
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
