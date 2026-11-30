import { http } from "./http";
import type {
  ApiResponse,
  CommandExecutionResult,
  VehicleStatusResponse,
} from "../types/vehicle";

export async function fetchVehicleStatus(
  vehicleId: string,
): Promise<VehicleStatusResponse> {
  const response = await http.get<ApiResponse<VehicleStatusResponse>>(
    `/vehicles/${vehicleId}/status`,
  );
  return response.data.data;
}

export async function setClimateTemperature(
  vehicleId: string,
  temperature: number,
): Promise<CommandExecutionResult> {
  const response = await http.post<ApiResponse<CommandExecutionResult>>(
    `/vehicles/${vehicleId}/commands`,
    {
      commandType: "SET_CLIMATE_TEMPERATURE",
      parameters: { temperature },
    },
    {
      headers: {
        "Idempotency-Key": `web-temperature-${crypto.randomUUID()}`,
      },
    },
  );
  return response.data.data;
}
