package com.example.aismartcockpit.assistant.pipeline;

import com.example.aismartcockpit.assistant.interpreter.ConfirmationInterpreter;
import com.example.aismartcockpit.assistant.model.AgentAction;
import com.example.aismartcockpit.assistant.model.AgentIntent;
import com.example.aismartcockpit.assistant.model.Confirmation;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Component
@Order(10)
public class ConfirmationTurnHandler implements TurnHandler {

	private static final String WORKFLOW_TOOL = "vehicle_workflow";
	private static final String CLIMATE_TOOL = "set_climate_temperature";

	private final ConfirmationInterpreter confirmationInterpreter;

	public ConfirmationTurnHandler(
			ConfirmationInterpreter confirmationInterpreter
	) {
		this.confirmationInterpreter = confirmationInterpreter;
	}

	@Override
	public Optional<TurnPlan> handle(TurnExecutionContext context) {
		Confirmation confirmation =
				confirmationInterpreter.interpret(context.message());
		if (confirmation != Confirmation.YES && confirmation != Confirmation.NO) {
			return Optional.empty();
		}

		boolean confirmed = confirmation == Confirmation.YES;
		if (!context.hasPendingAction()) {
			String reply = context.pendingExpired()
					? "刚才的车辆操作已经过期，请重新告诉我。"
					: confirmed
							? "当前没有等待确认的车辆操作。"
							: "当前没有待取消的车辆操作。";
			return Optional.of(TurnPlan.reply(
					"CONFIRMATION",
					AgentIntent.unsupported(),
					reply
			));
		}

		if (!confirmed) {
			return Optional.of(TurnPlan.clearPendingAndReply(
					"CONFIRMATION",
					AgentIntent.unsupported(),
					"已取消待确认的车辆操作。"
			));
		}

		List<AgentAction> actions = readPendingActions(context);
		if (actions.isEmpty()) {
			return Optional.of(TurnPlan.clearPendingAndReply(
					"CONFIRMATION",
					AgentIntent.unsupported(),
					"待确认操作无效，已取消。"
			));
		}

		return Optional.of(TurnPlan.execute(
				"CONFIRMATION",
				AgentIntent.executeActions(actions),
				actions,
				null,
				null,
				List.of()
		));
	}

	private List<AgentAction> readPendingActions(TurnExecutionContext context) {
		JsonNode parameters = context.pendingParameters();
		if (WORKFLOW_TOOL.equals(context.pendingTool())
				&& parameters != null
				&& parameters.isArray()) {
			List<AgentAction> actions = new ArrayList<>();
			for (int index = 0; index < parameters.size(); index++) {
				JsonNode node = parameters.get(index);
				String tool = node.path("tool").asString("");
				if (!tool.isBlank()) {
					actions.add(new AgentAction(tool, node.get("parameters")));
				}
			}
			return actions;
		}
		if (CLIMATE_TOOL.equals(context.pendingTool())) {
			return List.of(new AgentAction(CLIMATE_TOOL, parameters));
		}
		return List.of();
	}
}
