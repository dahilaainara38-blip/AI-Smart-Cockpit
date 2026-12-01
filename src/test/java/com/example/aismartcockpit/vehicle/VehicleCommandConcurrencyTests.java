package com.example.aismartcockpit.vehicle;

import com.example.aismartcockpit.command.model.CommandExecutionResult;
import com.example.aismartcockpit.command.model.CommandStatus;
import com.example.aismartcockpit.command.model.CommandType;
import com.example.aismartcockpit.command.model.CreateVehicleCommandRequest;
import com.example.aismartcockpit.command.repository.VehicleCommandRepository;
import com.example.aismartcockpit.common.error.BusinessException;
import com.example.aismartcockpit.vehicle.service.VehicleControlService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.SqlConfig;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:idempotency_concurrency;"
				+ "MODE=MySQL;DB_CLOSE_DELAY=-1"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Sql(
		scripts = "/test-data-reset.sql",
		config = @SqlConfig(transactionMode = SqlConfig.TransactionMode.ISOLATED)
)
class VehicleCommandConcurrencyTests {

	@Autowired
	private VehicleControlService vehicleControlService;

	@Autowired
	private VehicleCommandRepository commandRepository;

	@Autowired
	private ObjectMapper objectMapper;

	@Test
	void concurrentRequestsWithSameKeyAndPayloadExecuteOnce() throws Exception {
		String key = "concurrent-same-" + UUID.randomUUID();
		CreateVehicleCommandRequest request = temperatureRequest(24);
		ExecutorService executor = Executors.newFixedThreadPool(8);
		CountDownLatch start = new CountDownLatch(1);
		List<Future<CommandExecutionResult>> futures = new ArrayList<>();

		for (int index = 0; index < 8; index++) {
			futures.add(executor.submit(() -> {
				start.await();
				return vehicleControlService.executeCommand(
						"CAR-001",
						request,
						"concurrent-user",
						key
				);
			}));
		}

		start.countDown();
		List<CommandExecutionResult> results = new ArrayList<>();
		for (Future<CommandExecutionResult> future : futures) {
			results.add(future.get(10, TimeUnit.SECONDS));
		}
		executor.shutdownNow();

		assertThat(results).hasSize(8);
		assertThat(results).allMatch(result ->
				result.status() == CommandStatus.SUCCEEDED);
		assertThat(results.stream().map(CommandExecutionResult::commandId).distinct())
				.hasSize(1);
		assertThat(commandRepository.countByVehicleIdAndIdempotencyKey(
				"CAR-001",
				key
		)).isEqualTo(1);
	}

	@Test
	void concurrentRequestsWithSameKeyAndDifferentPayloadReturnOneConflict()
			throws Exception {
		String key = "concurrent-different-" + UUID.randomUUID();
		ExecutorService executor = Executors.newFixedThreadPool(2);
		CountDownLatch start = new CountDownLatch(1);
		List<Future<Object>> futures = List.of(
				executor.submit(() -> executeOrError(
						temperatureRequest(24),
						key,
						start
				)),
				executor.submit(() -> executeOrError(
						temperatureRequest(25),
						key,
						start
				))
		);

		start.countDown();
		List<Object> results = new ArrayList<>();
		for (Future<Object> future : futures) {
			results.add(future.get(10, TimeUnit.SECONDS));
		}
		executor.shutdownNow();

		assertThat(results.stream()
				.filter(CommandExecutionResult.class::isInstance)
				.count()).isEqualTo(1);
		assertThat(results.stream()
				.filter(BusinessException.class::isInstance)
				.map(BusinessException.class::cast)
				.toList())
				.singleElement()
				.satisfies(exception -> {
					assertThat(exception.getCode())
							.isEqualTo("IDEMPOTENCY_KEY_REUSED");
					assertThat(exception.getStatus())
							.isEqualTo(HttpStatus.CONFLICT);
				});
		assertThat(commandRepository.countByVehicleIdAndIdempotencyKey(
				"CAR-001",
				key
		)).isEqualTo(1);
	}

	private Object executeOrError(
			CreateVehicleCommandRequest request,
			String key,
			CountDownLatch start
	) throws InterruptedException {
		start.await();
		try {
			return vehicleControlService.executeCommand(
					"CAR-001",
					request,
					"concurrent-user",
					key
			);
		}
		catch (BusinessException exception) {
			return exception;
		}
	}

	private CreateVehicleCommandRequest temperatureRequest(int temperature) {
		return new CreateVehicleCommandRequest(
				CommandType.SET_CLIMATE_TEMPERATURE,
				objectMapper.createObjectNode().put("temperature", temperature)
		);
	}
}
