package com.example.aismartcockpit.command.model;

import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.JsonNode;

public record CreateVehicleCommandRequest(
		@NotNull CommandType commandType,
		@NotNull JsonNode parameters
) {
}
