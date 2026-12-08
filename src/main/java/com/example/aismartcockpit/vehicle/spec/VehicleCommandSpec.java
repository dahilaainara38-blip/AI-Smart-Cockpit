package com.example.aismartcockpit.vehicle.spec;

import com.example.aismartcockpit.command.model.CommandType;
import com.example.aismartcockpit.device.model.VehicleState;
import tools.jackson.databind.JsonNode;

/**
 * One cohesive vehicle command definition.
 *
 * <p>The typed parameter object is used only after the input has passed the
 * strict JSON contract check in {@link VehicleCommandCatalog}. This preserves
 * the existing REST API behavior while keeping command metadata, state
 * transition and receipt text together.</p>
 */
public interface VehicleCommandSpec<P> {

	CommandType commandType();

	String toolName();

	String toolDescription();

	Class<P> parameterType();

	default String validationErrorCode() {
		return "INVALID_PARAMETERS";
	}

	default String validationErrorCode(String field) {
		return validationErrorCode();
	}

	default boolean requiresConfirmation(P params) {
		return false;
	}

	default void validateExtra(P params) {
	}

	VehicleState apply(VehicleState state, P params);

	String describe(P params, boolean completed);
}
