export interface RealtimeSpeechEvent {
  type: "READY" | "PARTIAL" | "SENTENCE" | "COMPLETED" | "ERROR";
  text: string | null;
  message: string | null;
  taskId: string | null;
  confidence: number | null;
  index: number | null;
}

interface RealtimeSpeechOptions {
  onReady(taskId: string): void;
  onPartial(text: string, index: number): void;
  onSentence(
    text: string,
    confidence: number | null,
    index: number,
  ): void;
  onCompleted(text: string, taskId: string): void;
  onError(message: string): void;
  onUnexpectedClose(): void;
}

export interface RealtimeSpeechConnection {
  sendAudio(data: ArrayBuffer): void;
  stop(): void;
  close(): void;
}

export function connectRealtimeSpeech(
  options: RealtimeSpeechOptions,
): RealtimeSpeechConnection {
  const socket = new WebSocket(realtimeSpeechUrl());
  let closed = false;
  let completed = false;

  socket.addEventListener("message", (event) => {
    if (typeof event.data !== "string") {
      return;
    }
    const message = parseRealtimeEvent(event.data);
    if (!message) {
      return;
    }
    switch (message.type) {
      case "READY":
        options.onReady(message.taskId ?? "");
        break;
      case "PARTIAL":
        options.onPartial(message.text ?? "", message.index ?? 1);
        break;
      case "SENTENCE":
        options.onSentence(
          message.text ?? "",
          message.confidence,
          message.index ?? 1,
        );
        break;
      case "COMPLETED":
        completed = true;
        options.onCompleted(message.text ?? "", message.taskId ?? "");
        break;
      case "ERROR":
        options.onError(message.message ?? "实时语音识别失败");
        break;
    }
  });

  socket.addEventListener("error", () => {
    if (!closed) {
      options.onError("实时语音连接失败");
    }
  });

  socket.addEventListener("close", () => {
    if (!closed && !completed) {
      options.onUnexpectedClose();
    }
  });

  return {
    sendAudio(data) {
      if (socket.readyState === WebSocket.OPEN) {
        socket.send(data);
      }
    },
    stop() {
      if (socket.readyState === WebSocket.OPEN) {
        socket.send("STOP");
      }
    },
    close() {
      closed = true;
      if (
        socket.readyState === WebSocket.OPEN ||
        socket.readyState === WebSocket.CONNECTING
      ) {
        socket.close(1000, "recording finished");
      }
    },
  };
}

function parseRealtimeEvent(raw: string): RealtimeSpeechEvent | null {
  try {
    const value: unknown = JSON.parse(raw);
    if (
      typeof value !== "object" ||
      value === null ||
      !("type" in value) ||
      typeof value.type !== "string"
    ) {
      return null;
    }
    return value as RealtimeSpeechEvent;
  } catch {
    return null;
  }
}

function realtimeSpeechUrl(): string {
  const configuredBase = import.meta.env.VITE_WS_BASE_URL?.trim();
  if (configuredBase) {
    return `${configuredBase.replace(/\/$/, "")}/ws/v1/speech/realtime`;
  }
  const protocol = window.location.protocol === "https:" ? "wss:" : "ws:";
  return `${protocol}//${window.location.host}/ws/v1/speech/realtime`;
}
