import { computed, ref } from "vue";
import { defineStore } from "pinia";
import {
  fetchVehicleStatus,
  sendVehicleCommand,
  setClimateTemperature,
} from "../api/vehicle";
import {
  connectVehicleRealtime,
  type VehicleRealtimeEvent,
} from "../api/realtime";
import type {
  CommandExecutionResult,
  CommandType,
  VehicleState,
  VehicleStatusResponse,
} from "../types/vehicle";

const VEHICLE_ID = "CAR-001";
const MAX_TRACKED_EVENT_IDS = 200;

export const useVehicleStore = defineStore("vehicle", () => {
  const status = ref<VehicleStatusResponse | null>(null);
  const lastCommand = ref<CommandExecutionResult | null>(null);
  const loading = ref(false);
  const commandPending = ref(false);
  const realtimeConnected = ref(false);
  const error = ref("");
  const seenEventIds = new Set<string>();
  const eventIdOrder: string[] = [];
  let stopRealtime: (() => void) | null = null;

  const state = computed(() => status.value?.state ?? null);
  const stateVersion = computed(() => status.value?.stateVersion ?? 0);

  async function refresh() {
    loading.value = true;
    error.value = "";
    try {
      acceptStatus(await fetchVehicleStatus(VEHICLE_ID));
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
        acceptStatus({
          state: command.state,
          stateVersion: command.stateVersion,
        });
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
      acceptStatus({
        state: command.state,
        stateVersion: command.stateVersion,
      });
    }
  }

  function connectRealtime() {
    if (stopRealtime) {
      return;
    }
    stopRealtime = connectVehicleRealtime(VEHICLE_ID, {
      onConnectionChange(connected, reconnected) {
        realtimeConnected.value = connected;
        if (connected && (reconnected || status.value === null)) {
          void refresh();
        }
      },
      onEvent(event) {
        applyRealtimeEvent(event);
      },
    });
  }

  function disconnectRealtime() {
    stopRealtime?.();
    stopRealtime = null;
    realtimeConnected.value = false;
  }

  function applyRealtimeEvent(event: VehicleRealtimeEvent) {
    if (event.vehicleId !== VEHICLE_ID || wasEventSeen(event.eventId)) {
      return;
    }
    rememberEvent(event.eventId);

    if (event.eventType !== "DEVICE_STATE_CHANGED") {
      return;
    }
    const payload = readDeviceStatePayload(event.payload);
    if (payload) {
      acceptStatus(payload);
    }
  }

  function acceptStatus(next: VehicleStatusResponse): boolean {
    if (
      status.value !== null &&
      next.stateVersion < status.value.stateVersion
    ) {
      return false;
    }
    status.value = next;
    return true;
  }

  function wasEventSeen(eventId: string): boolean {
    return seenEventIds.has(eventId);
  }

  function rememberEvent(eventId: string) {
    seenEventIds.add(eventId);
    eventIdOrder.push(eventId);
    if (eventIdOrder.length > MAX_TRACKED_EVENT_IDS) {
      const expiredEventId = eventIdOrder.shift();
      if (expiredEventId) {
        seenEventIds.delete(expiredEventId);
      }
    }
  }

  return {
    status,
    state,
    stateVersion,
    lastCommand,
    loading,
    commandPending,
    realtimeConnected,
    error,
    refresh,
    applyTemperature,
    sendCommand,
    acceptCommand,
    connectRealtime,
    disconnectRealtime,
  };
});

function readDeviceStatePayload(
  payload: unknown,
): VehicleStatusResponse | null {
  if (
    typeof payload !== "object" ||
    payload === null ||
    !("state" in payload) ||
    !("stateVersion" in payload)
  ) {
    return null;
  }
  const candidate = payload as {
    state?: VehicleState;
    stateVersion?: number;
  };
  if (
    typeof candidate.stateVersion !== "number" ||
    !Number.isInteger(candidate.stateVersion) ||
    typeof candidate.state !== "object" ||
    candidate.state === null
  ) {
    return null;
  }
  return {
    state: candidate.state,
    stateVersion: candidate.stateVersion,
  };
}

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
