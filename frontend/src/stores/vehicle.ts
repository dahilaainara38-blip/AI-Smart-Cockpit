import { computed, ref } from "vue";
import { defineStore } from "pinia";
import {
  fetchVehicleStatus,
  sendVehicleCommand,
  setClimateTemperature,
} from "../api/vehicle";
import type {
  CommandExecutionResult,
  CommandType,
  VehicleStatusResponse,
} from "../types/vehicle";

const VEHICLE_ID = "CAR-001";

export const useVehicleStore = defineStore("vehicle", () => {
  const status = ref<VehicleStatusResponse | null>(null);
  const lastCommand = ref<CommandExecutionResult | null>(null);
  const loading = ref(false);
  const commandPending = ref(false);
  const error = ref("");

  const state = computed(() => status.value?.state ?? null);
  const stateVersion = computed(() => status.value?.stateVersion ?? 0);

  async function refresh() {
    loading.value = true;
    error.value = "";
    try {
      status.value = await fetchVehicleStatus(VEHICLE_ID);
    } catch (requestError) {
      error.value = readError(requestError);
    } finally {
      loading.value = false;
    }
  }

  async function applyTemperature(temperature: number) {
    commandPending.value = true;
    error.value = "";
    try {
      const command = await setClimateTemperature(VEHICLE_ID, temperature);
      lastCommand.value = command;
      if (command.status === "SUCCEEDED" && command.state) {
        status.value = {
          state: command.state,
          stateVersion: command.stateVersion,
        };
      } else {
        error.value = command.message;
      }
    } catch (requestError) {
      error.value = readError(requestError);
    } finally {
      commandPending.value = false;
    }
  }

  async function sendCommand(
    commandType: CommandType,
    parameters: Record<string, unknown>,
  ) {
    commandPending.value = true;
    error.value = "";
    try {
      const command = await sendVehicleCommand(
        VEHICLE_ID,
        commandType,
        parameters,
      );
      acceptCommand(command);
      if (command.status !== "SUCCEEDED") {
        error.value = command.message;
      }
      return command;
    } catch (requestError) {
      error.value = readError(requestError);
      return null;
    } finally {
      commandPending.value = false;
    }
  }

  function acceptCommand(command: CommandExecutionResult) {
    lastCommand.value = command;
    if (command.status === "SUCCEEDED" && command.state) {
      status.value = {
        state: command.state,
        stateVersion: command.stateVersion,
      };
    }
  }

  return {
    status,
    state,
    stateVersion,
    lastCommand,
    loading,
    commandPending,
    error,
    refresh,
    applyTemperature,
    sendCommand,
    acceptCommand,
  };
});

function readError(error: unknown): string {
  if (
    typeof error === "object" &&
    error !== null &&
    "response" in error
  ) {
    const response = (error as {
      response?: { data?: { message?: string } };
    }).response;
    if (response?.data?.message) {
      return response.data.message;
    }
  }
  return "无法连接车辆服务，请确认后端已启动";
}
