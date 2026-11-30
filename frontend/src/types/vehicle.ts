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

export interface VehicleState {
  vehicleId: string;
  online: boolean;
  powerState: string;
  parkingState: string;
  batteryLevel: number;
  climate: ClimateState;
  seat: SeatState;
  doors: DoorState;
}

export interface VehicleStatusResponse {
  stateVersion: number;
  state: VehicleState;
}

export type CommandType = "SET_CLIMATE_TEMPERATURE";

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
