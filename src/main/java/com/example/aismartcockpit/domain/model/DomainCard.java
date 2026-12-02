package com.example.aismartcockpit.domain.model;

import java.util.List;

public record DomainCard(
		String type,
		String title,
		String status,
		String summary,
		List<DomainCardItem> items
) {

	public DomainCard {
		items = items == null ? List.of() : List.copyOf(items);
	}
}
