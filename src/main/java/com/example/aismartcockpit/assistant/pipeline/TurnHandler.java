package com.example.aismartcockpit.assistant.pipeline;

import java.util.Optional;

/**
 * One deterministic stage in the assistant turn pipeline.
 *
 * <p>Handlers run outside database transactions, so model calls, domain
 * queries and vehicle commands never hold an outer transaction open.</p>
 */
public interface TurnHandler {

	Optional<TurnPlan> handle(TurnExecutionContext context);
}
