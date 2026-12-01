package com.example.aismartcockpit.assistant;

import com.example.aismartcockpit.assistant.agent.AgentRequestRouter;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AgentRequestRouterTests {

	private final AgentRequestRouter router = new AgentRequestRouter();

	@Test
	void routesBroadInspectionRequestsToDynamicAgent() {
		assertThat(router.requiresDynamicInspection(
				"帮我检查车况，看看怎么调整比较合适"
		)).isTrue();
	}

	@Test
	void keepsExplicitControlRequestsOnStructuredWorkflow() {
		assertThat(router.requiresDynamicInspection(
				"把空调调到24度并打开座椅通风"
		)).isFalse();
	}
}
