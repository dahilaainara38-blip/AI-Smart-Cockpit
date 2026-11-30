package com.example.aismartcockpit.device.model;

import tools.jackson.databind.JsonNode;

public record DeviceCommand(
		String commandType,
		JsonNode parameters
) {
}
