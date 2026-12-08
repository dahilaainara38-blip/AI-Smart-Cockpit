package com.example.aismartcockpit.assistant.pipeline;

import com.example.aismartcockpit.assistant.model.AgentIntent;
import com.example.aismartcockpit.domain.model.DomainOutcome;
import com.example.aismartcockpit.domain.service.CrossDomainOrchestrator;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@Order(40)
public class CrossDomainTurnHandler implements TurnHandler {

	private final CrossDomainOrchestrator orchestrator;

	public CrossDomainTurnHandler(CrossDomainOrchestrator orchestrator) {
		this.orchestrator = orchestrator;
	}

	@Override
	public Optional<TurnPlan> handle(TurnExecutionContext context) {
		DomainOutcome outcome = orchestrator.route(
				context.toInterpretationContext(),
				context.vehicleId()
		);
		if (!outcome.handled()) {
			return Optional.empty();
		}
		if (outcome.actions().isEmpty()) {
			return Optional.of(TurnPlan.reply(
					"DOMAIN_WORKFLOW",
					AgentIntent.domainQuery(),
					outcome.reply(),
					outcome.spokenText(),
					outcome.cards()
			));
		}
		AgentIntent intent = AgentIntent.executeActions(outcome.actions());
		if (outcome.requiresConfirmation()) {
			return Optional.of(TurnPlan.propose(
					"DOMAIN_WORKFLOW",
					intent,
					outcome.actions()
			));
		}
		return Optional.of(TurnPlan.execute(
				"DOMAIN_WORKFLOW",
				intent,
				outcome.actions(),
				outcome.reply(),
				outcome.spokenText(),
				outcome.cards()
		));
	}
}
