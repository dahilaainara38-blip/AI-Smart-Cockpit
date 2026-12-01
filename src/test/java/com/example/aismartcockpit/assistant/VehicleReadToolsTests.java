package com.example.aismartcockpit.assistant;

import com.example.aismartcockpit.assistant.agent.ToolInvocationTrace;
import com.example.aismartcockpit.assistant.agent.VehicleReadTools;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.SqlConfig;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
@Sql(
		scripts = "/test-data-reset.sql",
		config = @SqlConfig(transactionMode = SqlConfig.TransactionMode.ISOLATED)
)
class VehicleReadToolsTests {

	@Autowired
	private VehicleReadTools readTools;

	@Test
	void readsRealVehicleStateAndRecordsToolUse() {
		ToolInvocationTrace trace = new ToolInvocationTrace();
		ToolContext context = new ToolContext(Map.of(
				"vehicleId", "CAR-001",
				"toolInvocationTrace", trace
		));

		String status = readTools.getVehicleStatus(context);
		String climate = readTools.getClimateStatus(context);

		assertThat(status).contains("\"vehicleId\":\"CAR-001\"");
		assertThat(climate).contains("\"temperature\":26");
		assertThat(trace.toolNames()).containsExactly(
				"get_vehicle_status",
				"get_climate_status"
		);
	}
}
