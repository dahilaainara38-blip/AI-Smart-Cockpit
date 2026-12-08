package com.example.aismartcockpit.vehicle.spec;

import com.example.aismartcockpit.command.model.CommandType;
import com.example.aismartcockpit.common.error.BusinessException;
import com.example.aismartcockpit.device.model.VehicleState;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.ai.tool.metadata.ToolMetadata;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.lang.reflect.RecordComponent;

@Component
public class VehicleCommandCatalog {

	private final Map<CommandType, VehicleCommandSpec<?>> byType =
			new EnumMap<>(CommandType.class);
	private final Map<String, VehicleCommandSpec<?>> byToolName =
			new LinkedHashMap<>();
	private final ObjectMapper objectMapper;
	private final Validator validator;

	public VehicleCommandCatalog(
			List<VehicleCommandSpec<?>> specs,
			ObjectMapper objectMapper,
			Validator validator
	) {
		this.objectMapper = objectMapper;
		this.validator = validator;
		for (VehicleCommandSpec<?> spec : specs) {
			VehicleCommandSpec<?> duplicateType = byType.put(
					spec.commandType(),
					spec
			);
			VehicleCommandSpec<?> duplicateTool = byToolName.put(
					spec.toolName(),
					spec
			);
			if (duplicateType != null || duplicateTool != null) {
				throw new IllegalStateException(
						"duplicate vehicle command registration: "
								+ spec.commandType() + "/" + spec.toolName()
				);
			}
		}
	}

	public Collection<VehicleCommandSpec<?>> allSpecs() {
		return List.copyOf(byToolName.values());
	}

	public VehicleCommandSpec<?> requireByType(CommandType commandType) {
		VehicleCommandSpec<?> spec = byType.get(commandType);
		if (spec == null) {
			throw new BusinessException(
					"UNSUPPORTED_COMMAND",
					"unsupported command: " + commandType,
					HttpStatus.BAD_REQUEST
			);
		}
		return spec;
	}

	public VehicleCommandSpec<?> requireByToolName(String toolName) {
		VehicleCommandSpec<?> spec = byToolName.get(toolName);
		if (spec == null) {
			throw new BusinessException(
					"UNSUPPORTED_TOOL",
					"unsupported vehicle tool: " + toolName,
					HttpStatus.BAD_REQUEST
			);
		}
		return spec;
	}

	public CommandType commandTypeForTool(String toolName) {
		return requireByToolName(toolName).commandType();
	}

	public <P> P parseAndValidate(
			VehicleCommandSpec<P> spec,
			JsonNode parameters
	) {
		if (parameters == null || !parameters.isObject()) {
			throw invalidParameters(
					spec,
					null,
					"command parameters must be a JSON object"
			);
		}
		validateJsonTypes(spec, parameters);
		P parsed;
		try {
			parsed = objectMapper.treeToValue(parameters, spec.parameterType());
		}
		catch (JacksonException exception) {
			throw invalidParameters(
					spec,
					null,
					"invalid parameters for " + spec.toolName() + ": "
							+ exception.getOriginalMessage()
			);
		}
		Set<ConstraintViolation<P>> violations = validator.validate(parsed);
		if (!violations.isEmpty()) {
			ConstraintViolation<P> violation = violations.iterator().next();
			throw invalidParameters(
					spec,
					lastPathSegment(violation.getPropertyPath().toString()),
					violation.getMessage()
			);
		}
		spec.validateExtra(parsed);
		return parsed;
	}

	public VehicleState apply(
			CommandType commandType,
			VehicleState currentState,
			JsonNode parameters
	) {
		return applyTyped(requireByType(commandType), currentState, parameters);
	}

	public boolean requiresConfirmation(String toolName, JsonNode parameters) {
		VehicleCommandSpec<?> spec = requireByToolName(toolName);
		return requiresConfirmationTyped(spec, parameters);
	}

	public String describe(
			String toolName,
			JsonNode parameters,
			boolean completed
	) {
		VehicleCommandSpec<?> spec = byToolName.get(toolName);
		if (spec == null) {
			return completed ? "已完成车辆操作" : "完成车辆操作";
		}
		return describeTyped(spec, parameters, completed);
	}

	public String promptToolListing() {
		return byToolName.values().stream()
				.map(spec -> "- " + spec.toolName() + ": "
						+ spec.toolDescription())
				.collect(Collectors.joining("\n"));
	}

	public List<ToolCallback> buildConfirmationToolCallbacks() {
		return byToolName.values().stream()
				.map(this::buildConfirmationCallback)
				.toList();
	}

	private <P> VehicleState applyTyped(
			VehicleCommandSpec<P> spec,
			VehicleState currentState,
			JsonNode parameters
	) {
		return spec.apply(currentState, parseAndValidate(spec, parameters));
	}

	private <P> boolean requiresConfirmationTyped(
			VehicleCommandSpec<P> spec,
			JsonNode parameters
	) {
		return spec.requiresConfirmation(parseAndValidate(spec, parameters));
	}

	private <P> String describeTyped(
			VehicleCommandSpec<P> spec,
			JsonNode parameters,
			boolean completed
	) {
		try {
			P parsed = objectMapper.treeToValue(parameters, spec.parameterType());
			return spec.describe(parsed, completed);
		}
		catch (JacksonException exception) {
			return completed ? "已完成车辆操作" : "完成车辆操作";
		}
	}

	private <P> ToolCallback buildConfirmationCallback(VehicleCommandSpec<P> spec) {
		return FunctionToolCallback
				.<P, String>builder(
						spec.toolName(),
						(params, toolContext) ->
								"AWAITING_CONFIRMATION:" + spec.toolName()
				)
				.description(spec.toolDescription())
				.inputType(spec.parameterType())
				.toolMetadata(ToolMetadata.builder()
						.requiresConfirmation(true)
						.build())
				.build();
	}

	private BusinessException invalidParameters(
			VehicleCommandSpec<?> spec,
			String field,
			String message
	) {
		return new BusinessException(
				spec.validationErrorCode(field),
				message,
				HttpStatus.BAD_REQUEST
		);
	}

	private void validateJsonTypes(
			VehicleCommandSpec<?> spec,
			JsonNode parameters
	) {
		if (!spec.parameterType().isRecord()) {
			return;
		}
		for (RecordComponent component : spec.parameterType()
				.getRecordComponents()) {
			JsonNode value = parameters.get(component.getName());
			if (value == null || value.isNull()) {
				continue;
			}
			Class<?> type = component.getType();
			boolean valid = type == Integer.class
					? value.isIntegralNumber()
					: type == Boolean.class
							? value.isBoolean()
							: type != String.class || value.isString();
			if (!valid) {
				throw invalidParameters(
						spec,
						component.getName(),
						"parameters." + component.getName()
								+ " has an invalid JSON type"
				);
			}
		}
	}

	private String lastPathSegment(String path) {
		int separator = path.lastIndexOf('.');
		return separator < 0 ? path : path.substring(separator + 1);
	}
}
