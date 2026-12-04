package com.example.aismartcockpit.assistant.agent;

import com.example.aismartcockpit.assistant.model.AgentAction;
import com.example.aismartcockpit.assistant.tool.VehicleToolRegistry;
import com.example.aismartcockpit.command.model.CommandExecutionResult;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

@Component
public class VehicleWriteTools {

	private final VehicleToolRegistry toolRegistry;
	private final ObjectMapper objectMapper;

	public VehicleWriteTools(
			VehicleToolRegistry toolRegistry,
			ObjectMapper objectMapper
	) {
		this.toolRegistry = toolRegistry;
		this.objectMapper = objectMapper;
	}

	@Tool(
			name = "set_climate_power",
			description = "Turn the vehicle climate control on or off",
			requiresConfirmation = true
	)
	public String setClimatePower(
			@ToolParam(description = "true to turn climate on") boolean power,
			ToolContext context
	) {
		return execute("set_climate_power", Map.of("power", power), context);
	}

	@Tool(
			name = "set_climate_temperature",
			description = "Set the climate temperature in Celsius",
			requiresConfirmation = true
	)
	public String setClimateTemperature(
			@ToolParam(description = "temperature from 16 to 30 Celsius") int temperature,
			ToolContext context
	) {
		return execute(
				"set_climate_temperature",
				Map.of("temperature", temperature),
				context
		);
	}

	@Tool(
			name = "set_seat_ventilation",
			description = "Set seat ventilation level from 0 to 3",
			requiresConfirmation = true
	)
	public String setSeatVentilation(
			@ToolParam(description = "ventilation level from 0 to 3") int level,
			ToolContext context
	) {
		return execute("set_seat_ventilation", Map.of("level", level), context);
	}

	@Tool(
			name = "set_window_position",
			description = "Set window opening percentage",
			requiresConfirmation = true
	)
	public String setWindowPosition(
			@ToolParam(description = "ALL or a specific window") String position,
			@ToolParam(description = "opening percentage from 0 to 100") int percent,
			ToolContext context
	) {
		return execute(
				"set_window_position",
				Map.of("position", position, "percent", percent),
				context
		);
	}

	@Tool(
			name = "set_ambient_light",
			description = "Set ambient light power, hex color and brightness",
			requiresConfirmation = true
	)
	public String setAmbientLight(
			@ToolParam(description = "ambient light power") boolean power,
			@ToolParam(description = "color in #RRGGBB format") String color,
			@ToolParam(description = "brightness from 0 to 100") int brightness,
			ToolContext context
	) {
		return execute(
				"set_ambient_light",
				Map.of(
						"power", power,
						"color", color,
						"brightness", brightness
				),
				context
		);
	}

	@Tool(
			name = "set_door_lock",
			description = "Lock or unlock vehicle doors",
			requiresConfirmation = true
	)
	public String setDoorLock(
			@ToolParam(description = "true to lock, false to unlock") boolean locked,
			ToolContext context
	) {
		return execute("set_door_lock", Map.of("locked", locked), context);
	}

	@Tool(
			name = "set_climate_mode",
			description = "Set climate mode to AUTO, COOL, HEAT, DRY or FAN",
			requiresConfirmation = true
	)
	public String setClimateMode(
			@ToolParam(description = "AUTO, COOL, HEAT, DRY or FAN") String mode,
			ToolContext context
	) {
		return execute("set_climate_mode", Map.of("mode", mode), context);
	}

	@Tool(
			name = "set_climate_fan_level",
			description = "Set climate fan level from 0 to 5",
			requiresConfirmation = true
	)
	public String setClimateFanLevel(
			@ToolParam(description = "fan level from 0 to 5") int level,
			ToolContext context
	) {
		return execute(
				"set_climate_fan_level",
				Map.of("level", level),
				context
		);
	}

	@Tool(
			name = "set_air_care_mode",
			description = "Set air care mode and humidity",
			requiresConfirmation = true
	)
	public String setAirCareMode(
			@ToolParam(description = "AUTO, HUMIDIFY or CLEAN") String mode,
			@ToolParam(description = "humidity from 20 to 80") int humidity,
			@ToolParam(description = "ionizer enabled") boolean ionizer,
			ToolContext context
	) {
		return execute(
				"set_air_care_mode",
				Map.of(
						"mode", mode,
						"humidity", humidity,
						"ionizer", ionizer
				),
				context
		);
	}

	@Tool(
			name = "set_volume",
			description = "Set or mute cabin audio volume",
			requiresConfirmation = true
	)
	public String setVolume(
			@ToolParam(description = "volume from 0 to 100") int volume,
			@ToolParam(description = "true to mute cabin audio") boolean muted,
			ToolContext context
	) {
		return execute(
				"set_volume",
				Map.of("volume", volume, "muted", muted),
				context
		);
	}

	@Tool(
			name = "set_media_playback",
			description = "Start or pause mock cabin music",
			requiresConfirmation = true
	)
	public String setMediaPlayback(
			@ToolParam(description = "true to play, false to pause") boolean playing,
			@ToolParam(description = "song title") String track,
			@ToolParam(description = "artist name") String artist,
			ToolContext context
	) {
		return execute(
				"set_media_playback",
				Map.of("playing", playing, "track", track, "artist", artist),
				context
		);
	}

	private String execute(
			String tool,
			Map<String, Object> parameters,
			ToolContext context
	) {
		AgentAction action = new AgentAction(
				tool,
				objectMapper.valueToTree(parameters)
		);
		CommandExecutionResult result = toolRegistry.execute(
				(String) context.getContext().get("vehicleId"),
				action,
				(String) context.getContext().get("requestedBy"),
				(String) context.getContext().get("idempotencyKey")
		);
		return objectMapper.writeValueAsString(result);
	}
}
