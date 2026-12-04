package com.example.aismartcockpit.assistant;

import com.example.aismartcockpit.assistant.interpreter.DeepSeekIntentParser;
import com.example.aismartcockpit.assistant.model.AgentIntent;
import com.example.aismartcockpit.assistant.model.AgentIntentType;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;

class DeepSeekIntentParserTests {

	private final DeepSeekIntentParser parser =
			new DeepSeekIntentParser(new ObjectMapper());

	@Test
	void parsesAbsoluteTemperatureFromMarkdownWrappedResponse() {
		AgentIntent intent = parser.parse(
				"```json\n"
						+ "{\"action\":\"SET_CLIMATE_TEMPERATURE\","
						+ "\"temperature\":24,\"delta\":null}\n"
						+ "```"
		);

		assertThat(intent.type()).isEqualTo(
				AgentIntentType.SET_CLIMATE_TEMPERATURE
		);
		assertThat(intent.targetTemperature()).isEqualTo(24);
	}

	@Test
	void parsesRelativeTemperature() {
		AgentIntent intent = parser.parse(
				"{\"action\":\"SET_CLIMATE_TEMPERATURE\","
						+ "\"temperature\":null,\"delta\":-1}"
		);

		assertThat(intent.relativeDelta()).isEqualTo(-1);
	}

	@Test
	void parsesProposedTemperatureRequiringConfirmation() {
		AgentIntent intent = parser.parse(
				"{\"action\":\"PROPOSE_CLIMATE_TEMPERATURE\","
						+ "\"temperature\":null,\"delta\":-1}"
		);

		assertThat(intent.type()).isEqualTo(
				AgentIntentType.PROPOSE_CLIMATE_TEMPERATURE
		);
		assertThat(intent.relativeDelta()).isEqualTo(-1);
	}

	@Test
	void mapsUnknownActionToUnsupported() {
		AgentIntent intent = parser.parse(
				"{\"action\":\"OPEN_ALL_DOORS\","
						+ "\"temperature\":null,\"delta\":null}"
		);

		assertThat(intent.type()).isEqualTo(AgentIntentType.UNSUPPORTED);
	}

	@Test
	void parsesOrderedVehicleActionPlan() {
		AgentIntent intent = parser.parse("""
				{
				  "action":"EXECUTE_VEHICLE_ACTIONS",
				  "actions":[
				    {
				      "tool":"set_climate_temperature",
				      "parameters":{"temperature":24}
				    },
				    {
				      "tool":"set_seat_ventilation",
				      "parameters":{"level":1}
				    }
				  ]
				}
				""");

		assertThat(intent.type()).isEqualTo(
				AgentIntentType.EXECUTE_VEHICLE_ACTIONS
		);
		assertThat(intent.actions()).extracting("tool").containsExactly(
				"set_climate_temperature",
				"set_seat_ventilation"
		);
	}

	@Test
	void emptyActionPlanBecomesUnsupported() {
		AgentIntent intent = parser.parse(
				"{\"action\":\"PROPOSE_VEHICLE_ACTIONS\",\"actions\":[]}"
		);

		assertThat(intent.type()).isEqualTo(AgentIntentType.UNSUPPORTED);
	}

	@Test
	void parsesVolumeAndMediaActions() {
		AgentIntent intent = parser.parse("""
				{
				  "action":"EXECUTE_VEHICLE_ACTIONS",
				  "actions":[
				    {
				      "tool":"set_volume",
				      "parameters":{"volume":30,"muted":false}
				    },
				    {
				      "tool":"set_media_playback",
				      "parameters":{
				        "playing":true,
				        "track":"城市夜航",
				        "artist":"林间电台"
				      }
				    }
				  ]
				}
				""");

		assertThat(intent.actions()).extracting("tool").containsExactly(
				"set_volume",
				"set_media_playback"
		);
	}

	@Test
	void parsesFanLevelAndAirCareActions() {
		AgentIntent intent = parser.parse("""
				{
				  "action":"EXECUTE_VEHICLE_ACTIONS",
				  "actions":[
				    {
				      "tool":"set_climate_fan_level",
				      "parameters":{"level":3}
				    },
				    {
				      "tool":"set_air_care_mode",
				      "parameters":{"mode":"HUMIDIFY","humidity":55}
				    }
				  ]
				}
				""");

		assertThat(intent.actions()).extracting("tool").containsExactly(
				"set_climate_fan_level",
				"set_air_care_mode"
		);
	}
}
