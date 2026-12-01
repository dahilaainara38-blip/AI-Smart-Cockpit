package com.example.aismartcockpit.device.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record WindowState(Map<String, Integer> positions) {

	public static final List<String> POSITIONS = List.of(
			"FRONT_LEFT",
			"FRONT_RIGHT",
			"REAR_LEFT",
			"REAR_RIGHT"
	);

	public WindowState {
		Map<String, Integer> normalized = new LinkedHashMap<>();
		for (String position : POSITIONS) {
			normalized.put(
					position,
					positions == null ? 0 : positions.getOrDefault(position, 0)
			);
		}
		positions = Map.copyOf(normalized);
	}

	public static WindowState initial() {
		return new WindowState(Map.of());
	}

	public WindowState withPosition(String position, int percent) {
		Map<String, Integer> updated = new LinkedHashMap<>(positions);
		if ("ALL".equals(position)) {
			POSITIONS.forEach(item -> updated.put(item, percent));
		}
		else {
			updated.put(position, percent);
		}
		return new WindowState(updated);
	}
}
