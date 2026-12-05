export interface ApiResponse<T> {
  success: boolean;
  code: string;
  message: string;
  data: T;
  occurredAt: string;
}

export interface ClimateState {
  power: boolean;
  temperature: number;
  fanLevel: number;
  mode: string;
}

export interface SeatState {
  ventilation: number;
  heating: number;
}

export interface DoorState {
  locked: boolean;
}

export interface WindowState {
  positions: Record<string, number>;
}

export interface AmbientLightState {
  power: boolean;
  color: string;
  brightness: number;
}

export interface AudioState {
  volume: number;
  muted: boolean;
  playing: boolean;
  track: string;
  artist: string;
}

export interface AirCareState {
  mode: "AUTO" | "HUMIDIFY" | "CLEAN";
  humidity: number;
  ionizer: boolean;
}

export interface VehicleState {
  vehicleId: string;
  online: boolean;
  powerState: string;
  parkingState: string;
  batteryLevel: number;
  climate: ClimateState;
  seat: SeatState;
  doors: DoorState;
  windows: WindowState;
  ambientLight: AmbientLightState;
  audio: AudioState;
  airCare: AirCareState;
}

export interface VehicleStatusResponse {
  stateVersion: number;
  state: VehicleState;
}

export type CommandType =
  | "SET_CLIMATE_POWER"
  | "SET_CLIMATE_TEMPERATURE"
  | "SET_SEAT_VENTILATION"
  | "SET_WINDOW_POSITION"
  | "SET_AMBIENT_LIGHT"
  | "SET_DOOR_LOCK"
  | "SET_CLIMATE_MODE"
  | "SET_CLIMATE_FAN_LEVEL"
  | "SET_AIR_CARE_MODE"
  | "SET_VOLUME"
  | "SET_MEDIA_PLAYBACK";

export interface CommandExecutionResult {
  commandId: string;
  vehicleId: string;
  commandType: CommandType;
  status:
    | "CREATED"
    | "VALIDATING"
    | "QUEUED"
    | "DISPATCHED"
    | "EXECUTING"
    | "SUCCEEDED"
    | "FAILED"
    | "TIMEOUT"
    | "REJECTED"
    | "CANCELLED";
  state: VehicleState | null;
  stateVersion: number;
  message: string;
  createdAt: string;
  completedAt: string | null;
}

export interface AgentAction {
  tool: string;
  parameters: Record<string, unknown>;
}

export interface AgentIntent {
  type:
    | "SET_CLIMATE_TEMPERATURE"
    | "PROPOSE_CLIMATE_TEMPERATURE"
    | "EXECUTE_VEHICLE_ACTIONS"
    | "PROPOSE_VEHICLE_ACTIONS"
    | "DOMAIN_QUERY"
    | "MEMORY_OPERATION"
    | "CONVERSATION"
    | "UNSUPPORTED";
  targetTemperature: number | null;
  relativeDelta: number | null;
  actions: AgentAction[];
}

export interface AssistantTurnResponse {
  sessionId: string;
  reply: string;
  spokenText: string;
  interpreter:
    | "RULE_BASED"
    | "RULE_FAST"
    | "LLM"
    | "DEEPSEEK"
    | "DEEPSEEK_TOOL_CALL"
    | "DEEPSEEK_DYNAMIC"
    | "DEEPSEEK_CONVERSATION"
    | "DEEPSEEK_TOOL_CONFIRMATION"
    | "CONFIRMATION"
    | "MEMORY_SERVICE";
  intent: AgentIntent;
  toolName: string | null;
  command: CommandExecutionResult | null;
  commands: CommandExecutionResult[];
  cards: DomainCard[];
  sessionState: "IDLE" | "AWAITING_CONFIRMATION";
}

export interface DomainCardItem {
  label: string;
  value: string;
}

export interface DomainCard {
  type: "WEATHER" | "MUSIC" | "RESTAURANTS";
  title: string;
  status: string;
  summary: string;
  items: DomainCardItem[];
}
