package com.example.aismartcockpit.memory.model;

import java.util.List;

public record MemoryContext(
		String sessionSummary,
		List<MemoryPreferenceView> preferences,
		List<RecentOperationView> recentOperations,
		String activeItemType,
		List<String> activeItems,
		Integer activeIndex
) {

	public MemoryContext {
		preferences = preferences == null ? List.of() : List.copyOf(preferences);
		recentOperations = recentOperations == null
				? List.of()
				: List.copyOf(recentOperations);
		activeItems = activeItems == null ? List.of() : List.copyOf(activeItems);
	}

	public static MemoryContext empty() {
		return new MemoryContext(
				"",
				List.of(),
				List.of(),
				null,
				List.of(),
				null
		);
	}
}
