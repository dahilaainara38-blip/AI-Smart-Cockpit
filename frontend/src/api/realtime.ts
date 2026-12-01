export interface VehicleRealtimeEvent {
  eventId: string;
  eventType: "COMMAND_STATUS_CHANGED" | "DEVICE_STATE_CHANGED";
  vehicleId: string;
  commandId: string;
  occurredAt: string;
  payload: unknown;
}

interface VehicleRealtimeOptions {
  onEvent(event: VehicleRealtimeEvent): void;
  onConnectionChange(connected: boolean, reconnected: boolean): void;
}

const INITIAL_RECONNECT_DELAY_MS = 1_000;
const MAX_RECONNECT_DELAY_MS = 30_000;

export function connectVehicleRealtime(
  vehicleId: string,
  options: VehicleRealtimeOptions,
): () => void {
  let socket: WebSocket | null = null;
  let reconnectTimer: ReturnType<typeof setTimeout> | null = null;
  let reconnectAttempt = 0;
  let openedOnce = false;
  let stopped = false;

  function connect() {
    if (stopped) {
      return;
    }

    const currentSocket = new WebSocket(vehicleRealtimeUrl(vehicleId));
    socket = currentSocket;

    currentSocket.addEventListener("open", () => {
      if (stopped || socket !== currentSocket) {
        return;
      }
      const reconnected = openedOnce;
      openedOnce = true;
      reconnectAttempt = 0;
      options.onConnectionChange(true, reconnected);
    });

    currentSocket.addEventListener("message", (message) => {
      if (stopped || socket !== currentSocket || typeof message.data !== "string") {
        return;
      }
      const event = parseRealtimeEvent(message.data);
      if (event) {
        options.onEvent(event);
      }
    });

    currentSocket.addEventListener("close", () => {
      if (socket !== currentSocket) {
        return;
      }
      socket = null;
      if (stopped) {
        return;
      }
      options.onConnectionChange(false, false);
      scheduleReconnect();
    });
  }

  function scheduleReconnect() {
    if (stopped || reconnectTimer !== null) {
      return;
    }
    const exponentialDelay = Math.min(
      INITIAL_RECONNECT_DELAY_MS * 2 ** reconnectAttempt,
      MAX_RECONNECT_DELAY_MS,
    );
    reconnectAttempt += 1;
    reconnectTimer = setTimeout(() => {
      reconnectTimer = null;
      connect();
    }, exponentialDelay);
  }

  connect();

  return () => {
    stopped = true;
    if (reconnectTimer !== null) {
      clearTimeout(reconnectTimer);
      reconnectTimer = null;
    }
    const currentSocket = socket;
    socket = null;
    currentSocket?.close(1000, "page closed");
  };
}

function parseRealtimeEvent(raw: string): VehicleRealtimeEvent | null {
  try {
    const value: unknown = JSON.parse(raw);
    if (
      typeof value !== "object" ||
      value === null ||
      !("eventId" in value) ||
      !("eventType" in value) ||
      !("vehicleId" in value) ||
      !("payload" in value)
    ) {
      return null;
    }
    const event = value as Partial<VehicleRealtimeEvent>;
    if (
      typeof event.eventId !== "string" ||
      typeof event.vehicleId !== "string" ||
      (event.eventType !== "COMMAND_STATUS_CHANGED" &&
        event.eventType !== "DEVICE_STATE_CHANGED")
    ) {
      return null;
    }
    return event as VehicleRealtimeEvent;
  } catch {
    return null;
  }
}

function vehicleRealtimeUrl(vehicleId: string): string {
  const configuredBase = import.meta.env.VITE_WS_BASE_URL?.trim();
  if (configuredBase) {
    return `${configuredBase.replace(/\/$/, "")}/ws/v1/vehicles/${encodeURIComponent(vehicleId)}`;
  }
  const protocol = window.location.protocol === "https:" ? "wss:" : "ws:";
  return `${protocol}//${window.location.host}/ws/v1/vehicles/${encodeURIComponent(vehicleId)}`;
}
