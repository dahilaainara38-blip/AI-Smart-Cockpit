package com.example.aismartcockpit.vehicle.spec;

import com.example.aismartcockpit.command.model.CommandType;
import com.example.aismartcockpit.common.error.BusinessException;
import com.example.aismartcockpit.device.model.VehicleState;
import com.example.aismartcockpit.device.model.WindowState;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;

import java.util.Set;

@Configuration
public class StandardVehicleCommandSpecs {

	private static final Set<String> CLIMATE_MODES = Set.of(
			"AUTO", "COOL", "HEAT", "DRY", "FAN"
	);
	private static final Set<String> AIR_CARE_MODES = Set.of(
			"AUTO", "HUMIDIFY", "CLEAN"
	);

	public record ClimatePowerParams(
			@NotNull(message = "parameters.power must be a boolean")
			Boolean power
	) {
	}

	public record ClimateTemperatureParams(
			@NotNull(message = "parameters.temperature must be an integer")
			@Min(value = 16, message = "temperature must be between 16 and 30")
			@Max(value = 30, message = "temperature must be between 16 and 30")
			Integer temperature
	) {
	}

	public record SeatVentilationParams(
			@NotNull(message = "parameters.level must be an integer")
			@Min(value = 0, message = "seat ventilation level must be between 0 and 3")
			@Max(value = 3, message = "seat ventilation level must be between 0 and 3")
			Integer level
	) {
	}

	public record WindowPositionParams(
			@NotNull(message = "parameters.position must be a string")
			String position,
			@NotNull(message = "window percent must be between 0 and 100")
			@Min(value = 0, message = "window percent must be between 0 and 100")
			@Max(value = 100, message = "window percent must be between 0 and 100")
			Integer percent
	) {
	}

	public record AmbientLightParams(
			Boolean power,
			@Pattern(
					regexp = "^#[0-9A-Fa-f]{6}$",
					message = "ambient light color must use #RRGGBB"
			)
			String color,
			@Min(value = 0, message = "ambient light brightness must be between 0 and 100")
			@Max(value = 100, message = "ambient light brightness must be between 0 and 100")
			Integer brightness
	) {
	}

	public record DoorLockParams(
			@NotNull(message = "parameters.locked must be a boolean")
			Boolean locked
	) {
	}

	public record ClimateModeParams(
			@NotNull(message = "climate mode must be AUTO, COOL, HEAT, DRY or FAN")
			String mode
	) {
	}

	public record ClimateFanLevelParams(
			@NotNull(message = "fan level must be between 0 and 5")
			@Min(value = 0, message = "fan level must be between 0 and 5")
			@Max(value = 5, message = "fan level must be between 0 and 5")
			Integer level
	) {
	}

	public record AirCareModeParams(
			@NotNull(message = "air care mode must be AUTO, HUMIDIFY or CLEAN")
			String mode,
			@Min(value = 20, message = "air care humidity must be between 20 and 80")
			@Max(value = 80, message = "air care humidity must be between 20 and 80")
			Integer humidity,
			Boolean ionizer
	) {
	}

	public record VolumeParams(
			@Min(value = 0, message = "volume must be between 0 and 100")
			@Max(value = 100, message = "volume must be between 0 and 100")
			Integer volume,
			Boolean muted
	) {
	}

	public record MediaPlaybackParams(
			@NotNull(message = "parameters.playing must be a boolean")
			Boolean playing,
			@Size(max = 128, message = "track must be a string with at most 128 characters")
			String track,
			@Size(max = 128, message = "artist must be a string with at most 128 characters")
			String artist
	) {
	}

	@Bean
	public VehicleCommandSpec<ClimatePowerParams> setClimatePowerSpec() {
		return new VehicleCommandSpec<>() {
			@Override
			public CommandType commandType() {
				return CommandType.SET_CLIMATE_POWER;
			}

			@Override
			public String toolName() {
				return "set_climate_power";
			}

			@Override
			public String toolDescription() {
				return "Turn the vehicle climate control on or off";
			}

			@Override
			public Class<ClimatePowerParams> parameterType() {
				return ClimatePowerParams.class;
			}

			@Override
			public String validationErrorCode() {
				return "INVALID_CLIMATE_POWER";
			}

			@Override
			public VehicleState apply(VehicleState state, ClimatePowerParams params) {
				return state.withClimatePower(params.power());
			}

			@Override
			public String describe(ClimatePowerParams params, boolean completed) {
				return (completed ? "已" : "") + "把空调"
						+ (Boolean.TRUE.equals(params.power()) ? "打开" : "关闭");
			}
		};
	}

	@Bean
	public VehicleCommandSpec<ClimateTemperatureParams> setClimateTemperatureSpec() {
		return new VehicleCommandSpec<>() {
			@Override
			public CommandType commandType() {
				return CommandType.SET_CLIMATE_TEMPERATURE;
			}

			@Override
			public String toolName() {
				return "set_climate_temperature";
			}

			@Override
			public String toolDescription() {
				return "Set the climate temperature in Celsius (16 to 30)";
			}

			@Override
			public Class<ClimateTemperatureParams> parameterType() {
				return ClimateTemperatureParams.class;
			}

			@Override
			public String validationErrorCode() {
				return "INVALID_TEMPERATURE";
			}

			@Override
			public VehicleState apply(VehicleState state, ClimateTemperatureParams params) {
				return state.withClimateTemperature(params.temperature());
			}

			@Override
			public String describe(ClimateTemperatureParams params, boolean completed) {
				return (completed ? "已" : "") + "把空调设置为"
						+ params.temperature() + "摄氏度";
			}
		};
	}

	@Bean
	public VehicleCommandSpec<SeatVentilationParams> setSeatVentilationSpec() {
		return new VehicleCommandSpec<>() {
			@Override
			public CommandType commandType() {
				return CommandType.SET_SEAT_VENTILATION;
			}

			@Override
			public String toolName() {
				return "set_seat_ventilation";
			}

			@Override
			public String toolDescription() {
				return "Set seat ventilation level from 0 to 3";
			}

			@Override
			public Class<SeatVentilationParams> parameterType() {
				return SeatVentilationParams.class;
			}

			@Override
			public String validationErrorCode() {
				return "INVALID_SEAT_VENTILATION";
			}

			@Override
			public VehicleState apply(VehicleState state, SeatVentilationParams params) {
				return state.withSeatVentilation(params.level());
			}

			@Override
			public String describe(SeatVentilationParams params, boolean completed) {
				return (completed ? "已" : "") + "把座椅通风设置为"
						+ params.level() + "档";
			}
		};
	}

	@Bean
	public VehicleCommandSpec<WindowPositionParams> setWindowPositionSpec() {
		return new VehicleCommandSpec<>() {
			@Override
			public CommandType commandType() {
				return CommandType.SET_WINDOW_POSITION;
			}

			@Override
			public String toolName() {
				return "set_window_position";
			}

			@Override
			public String toolDescription() {
				return "Set window opening percentage (position: ALL or a specific window, percent: 0 to 100)";
			}

			@Override
			public Class<WindowPositionParams> parameterType() {
				return WindowPositionParams.class;
			}

			@Override
			public String validationErrorCode(String field) {
				if ("percent".equals(field)) {
					return "INVALID_WINDOW_PERCENT";
				}
				return "INVALID_WINDOW_POSITION";
			}

			@Override
			public void validateExtra(WindowPositionParams params) {
				if (!"ALL".equals(params.position())
						&& !WindowState.POSITIONS.contains(params.position())) {
					throw new BusinessException(
							"INVALID_WINDOW_POSITION",
							"unsupported window position: " + params.position(),
							HttpStatus.BAD_REQUEST
					);
				}
			}

			@Override
			public VehicleState apply(VehicleState state, WindowPositionParams params) {
				return state.withWindowPosition(params.position(), params.percent());
			}

			@Override
			public String describe(WindowPositionParams params, boolean completed) {
				return (completed ? "已" : "") + "把车窗开度设置为"
						+ params.percent() + "%";
			}
		};
	}

	@Bean
	public VehicleCommandSpec<AmbientLightParams> setAmbientLightSpec() {
		return new VehicleCommandSpec<>() {
			@Override
			public CommandType commandType() {
				return CommandType.SET_AMBIENT_LIGHT;
			}

			@Override
			public String toolName() {
				return "set_ambient_light";
			}

			@Override
			public String toolDescription() {
				return "Set ambient light power, #RRGGBB hex color, and brightness (0 to 100)";
			}

			@Override
			public Class<AmbientLightParams> parameterType() {
				return AmbientLightParams.class;
			}

			@Override
			public String validationErrorCode() {
				return "INVALID_AMBIENT_LIGHT";
			}

			@Override
			public void validateExtra(AmbientLightParams params) {
				if (params.power() == null
						&& params.color() == null
						&& params.brightness() == null) {
					throw new BusinessException(
							"INVALID_AMBIENT_LIGHT",
							"at least one ambient light parameter is required",
							HttpStatus.BAD_REQUEST
					);
				}
			}

			@Override
			public VehicleState apply(VehicleState state, AmbientLightParams params) {
				return state.withAmbientLight(
						params.power() == null
								? state.ambientLight().power()
								: params.power(),
						params.color() == null
								? state.ambientLight().color()
								: params.color(),
						params.brightness() == null
								? state.ambientLight().brightness()
								: params.brightness()
				);
			}

			@Override
			public String describe(AmbientLightParams params, boolean completed) {
				String prefix = completed ? "已" : "";
				if (params.power() != null) {
					return prefix + "把氛围灯"
							+ (params.power() ? "打开" : "关闭");
				}
				if (params.color() != null) {
					return prefix + "把氛围灯颜色设置为" + params.color();
				}
				return prefix + "把氛围灯亮度设置为"
						+ params.brightness() + "%";
			}
		};
	}

	@Bean
	public VehicleCommandSpec<DoorLockParams> setDoorLockSpec() {
		return new VehicleCommandSpec<>() {
			@Override
			public CommandType commandType() {
				return CommandType.SET_DOOR_LOCK;
			}

			@Override
			public String toolName() {
				return "set_door_lock";
			}

			@Override
			public String toolDescription() {
				return "Lock or unlock vehicle doors (true to lock, false to unlock)";
			}

			@Override
			public Class<DoorLockParams> parameterType() {
				return DoorLockParams.class;
			}

			@Override
			public String validationErrorCode() {
				return "INVALID_DOOR_LOCK";
			}

			@Override
			public boolean requiresConfirmation(DoorLockParams params) {
				return true;
			}

			@Override
			public VehicleState apply(VehicleState state, DoorLockParams params) {
				return state.withDoorLocked(params.locked());
			}

			@Override
			public String describe(DoorLockParams params, boolean completed) {
				return (completed ? "已" : "") + "把车门"
						+ (Boolean.TRUE.equals(params.locked()) ? "锁定" : "解锁");
			}
		};
	}

	@Bean
	public VehicleCommandSpec<ClimateModeParams> setClimateModeSpec() {
		return new VehicleCommandSpec<>() {
			@Override
			public CommandType commandType() {
				return CommandType.SET_CLIMATE_MODE;
			}

			@Override
			public String toolName() {
				return "set_climate_mode";
			}

			@Override
			public String toolDescription() {
				return "Set climate mode to AUTO, COOL, HEAT, DRY or FAN";
			}

			@Override
			public Class<ClimateModeParams> parameterType() {
				return ClimateModeParams.class;
			}

			@Override
			public String validationErrorCode() {
				return "INVALID_CLIMATE_MODE";
			}

			@Override
			public void validateExtra(ClimateModeParams params) {
				if (!CLIMATE_MODES.contains(params.mode())) {
					throw new BusinessException(
							"INVALID_CLIMATE_MODE",
							"climate mode must be AUTO, COOL, HEAT, DRY or FAN",
							HttpStatus.BAD_REQUEST
					);
				}
			}

			@Override
			public VehicleState apply(VehicleState state, ClimateModeParams params) {
				return state.withClimateMode(params.mode());
			}

			@Override
			public String describe(ClimateModeParams params, boolean completed) {
				return (completed ? "已" : "") + "把空调切换到"
						+ climateModeLabel(params.mode());
			}
		};
	}

	@Bean
	public VehicleCommandSpec<ClimateFanLevelParams> setClimateFanLevelSpec() {
		return new VehicleCommandSpec<>() {
			@Override
			public CommandType commandType() {
				return CommandType.SET_CLIMATE_FAN_LEVEL;
			}

			@Override
			public String toolName() {
				return "set_climate_fan_level";
			}

			@Override
			public String toolDescription() {
				return "Set climate fan level from 0 to 5";
			}

			@Override
			public Class<ClimateFanLevelParams> parameterType() {
				return ClimateFanLevelParams.class;
			}

			@Override
			public String validationErrorCode() {
				return "INVALID_FAN_LEVEL";
			}

			@Override
			public VehicleState apply(VehicleState state, ClimateFanLevelParams params) {
				return state.withClimateFanLevel(params.level());
			}

			@Override
			public String describe(ClimateFanLevelParams params, boolean completed) {
				return (completed ? "已" : "") + "把风速设置为"
						+ params.level() + "档";
			}
		};
	}

	@Bean
	public VehicleCommandSpec<AirCareModeParams> setAirCareModeSpec() {
		return new VehicleCommandSpec<>() {
			@Override
			public CommandType commandType() {
				return CommandType.SET_AIR_CARE_MODE;
			}

			@Override
			public String toolName() {
				return "set_air_care_mode";
			}

			@Override
			public String toolDescription() {
				return "Set air care mode (AUTO, HUMIDIFY, CLEAN), humidity (20-80), and ionizer";
			}

			@Override
			public Class<AirCareModeParams> parameterType() {
				return AirCareModeParams.class;
			}

			@Override
			public String validationErrorCode(String field) {
				return switch (field) {
					case "humidity" -> "INVALID_AIR_CARE_HUMIDITY";
					case "ionizer" -> "INVALID_AIR_CARE_IONIZER";
					default -> "INVALID_AIR_CARE_MODE";
				};
			}

			@Override
			public String validationErrorCode() {
				return "INVALID_AIR_CARE_MODE";
			}

			@Override
			public void validateExtra(AirCareModeParams params) {
				if (!AIR_CARE_MODES.contains(params.mode())) {
					throw new BusinessException(
							"INVALID_AIR_CARE_MODE",
							"air care mode must be AUTO, HUMIDIFY or CLEAN",
							HttpStatus.BAD_REQUEST
					);
				}
			}

			@Override
			public VehicleState apply(VehicleState state, AirCareModeParams params) {
				return state.withAirCare(
						params.mode(),
						params.humidity() == null
								? state.airCare().humidity()
								: params.humidity(),
						params.ionizer() == null
								? state.airCare().ionizer()
								: params.ionizer()
				);
			}

			@Override
			public String describe(AirCareModeParams params, boolean completed) {
				return (completed ? "已" : "") + "把空气护理设置为"
						+ airCareModeLabel(params.mode());
			}
		};
	}

	@Bean
	public VehicleCommandSpec<VolumeParams> setVolumeSpec() {
		return new VehicleCommandSpec<>() {
			@Override
			public CommandType commandType() {
				return CommandType.SET_VOLUME;
			}

			@Override
			public String toolName() {
				return "set_volume";
			}

			@Override
			public String toolDescription() {
				return "Set cabin audio volume (0 to 100) or mute state";
			}

			@Override
			public Class<VolumeParams> parameterType() {
				return VolumeParams.class;
			}

			@Override
			public String validationErrorCode() {
				return "INVALID_VOLUME";
			}

			@Override
			public void validateExtra(VolumeParams params) {
				if (params.volume() == null && params.muted() == null) {
					throw new BusinessException(
							"INVALID_VOLUME",
							"at least one of volume or muted is required",
							HttpStatus.BAD_REQUEST
					);
				}
			}

			@Override
			public VehicleState apply(VehicleState state, VolumeParams params) {
				return state.withVolume(
						params.volume() == null
								? state.audio().volume()
								: params.volume(),
						params.muted() == null
								? state.audio().muted()
								: params.muted()
				);
			}

			@Override
			public String describe(VolumeParams params, boolean completed) {
				String prefix = completed ? "已" : "";
				if (params.volume() == null) {
					return prefix + (Boolean.TRUE.equals(params.muted())
							? "将音量静音"
							: "取消音量静音");
				}
				return prefix + "把音量设置为" + params.volume() + "%";
			}
		};
	}

	@Bean
	public VehicleCommandSpec<MediaPlaybackParams> setMediaPlaybackSpec() {
		return new VehicleCommandSpec<>() {
			@Override
			public CommandType commandType() {
				return CommandType.SET_MEDIA_PLAYBACK;
			}

			@Override
			public String toolName() {
				return "set_media_playback";
			}

			@Override
			public String toolDescription() {
				return "Start or pause cabin music playback with optional track and artist";
			}

			@Override
			public Class<MediaPlaybackParams> parameterType() {
				return MediaPlaybackParams.class;
			}

			@Override
			public String validationErrorCode() {
				return "INVALID_MEDIA_PLAYBACK";
			}

			@Override
			public VehicleState apply(VehicleState state, MediaPlaybackParams params) {
				return state.withMediaPlayback(
						params.playing(),
						params.track() == null
								? state.audio().track()
								: params.track(),
						params.artist() == null
								? state.audio().artist()
								: params.artist()
				);
			}

			@Override
			public String describe(MediaPlaybackParams params, boolean completed) {
				return (completed ? "已" : "")
						+ (Boolean.TRUE.equals(params.playing())
								? "开始播放音乐"
								: "暂停音乐");
			}
		};
	}

	private String climateModeLabel(String mode) {
		return switch (mode) {
			case "DRY" -> "除湿模式";
			case "COOL" -> "制冷模式";
			case "HEAT" -> "制热模式";
			case "FAN" -> "送风模式";
			default -> "自动模式";
		};
	}

	private String airCareModeLabel(String mode) {
		return switch (mode) {
			case "HUMIDIFY" -> "加湿模式";
			case "CLEAN" -> "净化模式";
			default -> "自动模式";
		};
	}
}
