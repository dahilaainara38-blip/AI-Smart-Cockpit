package com.example.aismartcockpit.memory;

import com.example.aismartcockpit.assistant.model.AssistantTurnResponse;
import com.example.aismartcockpit.assistant.service.AssistantService;
import com.example.aismartcockpit.command.model.CommandStatus;
import com.example.aismartcockpit.memory.repository.AssistantSessionSummaryRepository;
import com.example.aismartcockpit.memory.service.MemoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.SqlConfig;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
@Sql(
		scripts = "/test-data-reset.sql",
		config = @SqlConfig(transactionMode = SqlConfig.TransactionMode.ISOLATED)
)
class MemoryServiceTests {

	@Autowired
	private MemoryService memoryService;

	@Autowired
	private AssistantService assistantService;

	@Autowired
	private AssistantSessionSummaryRepository summaryRepository;

	@Test
	void temporaryCommandDoesNotBecomeLongTermMemory() {
		var result = memoryService.extractAndStore(
				"把空调调到24度",
				"demo-user",
				"CAR-001",
				"SES-MEMORY-TEMP",
				"MSG-MEMORY-TEMP"
		);

		assertThat(result.created()).isFalse();
		assertThat(memoryService.listActive("demo-user")).isEmpty();
	}

	@Test
	void explicitPreferenceIsSavedAndAppliedInLaterTurn() {
		AssistantTurnResponse saved = assistantService.handleTurn(
				"以后默认24度",
				null,
				"memory-save-default"
		);

		assertThat(saved.interpreter()).isEqualTo("MEMORY_SERVICE");
		assertThat(saved.command()).isNull();
		assertThat(memoryService.listActive("demo-user"))
				.singleElement()
				.satisfies(memory -> {
					assertThat(memory.memoryKey())
							.isEqualTo("default_ac_temperature");
					assertThat(memory.value().path("temperature").asInt())
							.isEqualTo(24);
				});

		AssistantTurnResponse applied = assistantService.handleTurn(
				"按默认温度调整",
				null,
				"memory-apply-default"
		);

		assertThat(applied.sessionId()).isNotEqualTo(saved.sessionId());
		assertThat(applied.command()).isNotNull();
		assertThat(applied.command().status())
				.isEqualTo(CommandStatus.SUCCEEDED);
		assertThat(applied.command().state().climate().temperature())
				.isEqualTo(24);
	}

	@Test
	void inferredPreferenceWaitsForConfirmation() {
		var extraction = memoryService.extractAndStore(
				"你上次回答太啰嗦",
				"demo-user",
				"CAR-001",
				"SES-MEMORY-INFER",
				"MSG-MEMORY-INFER"
		);

		assertThat(extraction.created()).isTrue();
		assertThat(extraction.pending()).isTrue();
		assertThat(memoryService.listActive("demo-user")).isEmpty();
		var candidate = memoryService.listPending("demo-user").getFirst();
		var confirmed = memoryService.confirmCandidate(
				candidate.id(),
				"demo-user"
		);
		assertThat(confirmed.memoryKey())
				.isEqualTo("assistant_response_style");
		assertThat(confirmed.value().path("style").asString())
				.isEqualTo("BRIEF");
		assertThat(memoryService.listPending("demo-user")).isEmpty();
	}

	@Test
	void memoryIsIsolatedBetweenUsersAndCanBeDeleted() {
		memoryService.extractAndStore(
				"以后默认24度",
				"alice",
				"CAR-001",
				"SES-ALICE",
				"MSG-ALICE"
		);
		memoryService.extractAndStore(
				"以后默认26度",
				"bob",
				"CAR-001",
				"SES-BOB",
				"MSG-BOB"
		);

		assertThat(memoryService.listActive("alice"))
				.singleElement()
				.extracting(memory -> memory.value().path("temperature").asInt())
				.isEqualTo(24);
		assertThat(memoryService.listActive("bob"))
				.singleElement()
				.extracting(memory -> memory.value().path("temperature").asInt())
				.isEqualTo(26);

		String aliceMemoryId = memoryService.listActive("alice").getFirst().id();
		memoryService.delete(aliceMemoryId, "alice");
		assertThat(memoryService.listActive("alice")).isEmpty();
		assertThat(memoryService.listActive("bob")).hasSize(1);
	}

	@Test
	void disabledExtractionAndRetrievalStopLongTermMemoryUse() {
		memoryService.updateSettings("demo-user", false, false);

		var extraction = memoryService.extractAndStore(
				"以后默认24度",
				"demo-user",
				"CAR-001",
				"SES-MEMORY-DISABLED",
				"MSG-MEMORY-DISABLED"
		);

		assertThat(extraction.created()).isFalse();
		assertThat(memoryService.activePreferences(
				"demo-user",
				"CAR-001"
		)).isEmpty();
	}

	@Test
	void secondPresentedItemCanBeReferencedWithoutLongTermMemory() {
		AssistantTurnResponse restaurants = assistantService.handleTurn(
				"帮我找附近的餐厅",
				null,
				"restaurant-memory-reference"
		);

		AssistantTurnResponse referenced = assistantService.handleTurn(
				"第二个",
				restaurants.sessionId(),
				"restaurant-memory-second"
		);

		assertThat(referenced.command()).isNull();
		assertThat(referenced.interpreter()).isEqualTo("MEMORY_SERVICE");
		assertThat(referenced.reply()).contains("江畔面屋");
	}

	@Test
	void restaurantAttributeReferencesResolveVisibleItems() {
		AssistantTurnResponse restaurants = assistantService.handleTurn(
				"帮我找附近的餐厅",
				null,
				"restaurant-attributes"
		);
		AssistantTurnResponse cheapest = assistantService.handleTurn(
				"那个便宜的",
				restaurants.sessionId(),
				"restaurant-cheapest"
		);
		AssistantTurnResponse highestRated = assistantService.handleTurn(
				"评分最高的那家",
				restaurants.sessionId(),
				"restaurant-rating"
		);
		AssistantTurnResponse nearest = assistantService.handleTurn(
				"离我最近的",
				restaurants.sessionId(),
				"restaurant-nearest"
		);

		assertThat(cheapest.reply()).contains("江畔面屋");
		assertThat(highestRated.reply()).contains("南岸小馆");
		assertThat(nearest.reply()).contains("南岸小馆");
		assertThat(List.of(cheapest, highestRated, nearest))
				.allMatch(response ->
						"MEMORY_SERVICE".equals(response.interpreter())
								&& response.command() == null
				);
	}

	@Test
	void recentOperationCanBeRecalledAfterExecution() {
		AssistantTurnResponse command = assistantService.handleTurn(
				"把空调调到24度",
				null,
				"recent-operation-command"
		);
		AssistantTurnResponse recalled = assistantService.handleTurn(
				"刚才最后设置了什么",
				command.sessionId(),
				"recent-operation-recall"
		);

		assertThat(recalled.command()).isNull();
		assertThat(recalled.interpreter()).isEqualTo("MEMORY_SERVICE");
		assertThat(recalled.reply()).contains("空调温度设为24摄氏度");
		assertThat(recalled.reply()).contains("SUCCEEDED");
	}

	@Test
	void conversationBeyondTenTurnsCreatesBoundedSummary() {
		String sessionId = null;
		for (int index = 0; index < 11; index++) {
			AssistantTurnResponse response = assistantService.handleTurn(
					"把空调调到" + (20 + index) + "度",
					sessionId,
					"summary-turn-" + index
			);
			sessionId = response.sessionId();
		}

		assertThat(summaryRepository.findById(sessionId)).isPresent();
		String summary = summaryRepository.findById(sessionId)
				.orElseThrow()
				.getSummaryJson();
		assertThat(summary).contains("用户", "助手");
		assertThat(summaryRepository.findById(sessionId)
				.orElseThrow()
				.getSummaryTokens()).isLessThan(1_000);
	}
}
