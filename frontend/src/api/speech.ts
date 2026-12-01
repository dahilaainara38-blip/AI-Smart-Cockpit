import { http } from "./http";
import type { ApiResponse } from "../types/vehicle";

export interface SpeechTranscriptionResponse {
  requestId: string;
  provider: string;
  status: "PLACEHOLDER" | "COMPLETED";
  transcript: string;
  confidence: number | null;
  audioBytes: number;
}

export interface SpeechSynthesisResponse {
  requestId: string;
  provider: string;
  status: "PLACEHOLDER" | "COMPLETED";
  text: string;
  format: string;
  audioUrl: string | null;
  audioBase64: string | null;
}

export async function transcribeAudio(
  audio: Blob,
): Promise<SpeechTranscriptionResponse> {
  const form = new FormData();
  form.append("audio", audio, audioFilename(audio.type));
  const response = await http.post<ApiResponse<SpeechTranscriptionResponse>>(
    "/speech/transcriptions",
    form,
  );
  return response.data.data;
}

export async function synthesizeSpeech(
  text: string,
): Promise<SpeechSynthesisResponse> {
  const response = await http.post<ApiResponse<SpeechSynthesisResponse>>(
    "/speech/syntheses",
    { text },
  );
  return response.data.data;
}

function audioFilename(contentType: string): string {
  if (contentType.includes("wav")) {
    return "voice.wav";
  }
  if (contentType.includes("mp4")) {
    return "voice.m4a";
  }
  if (contentType.includes("ogg")) {
    return "voice.ogg";
  }
  return "voice.webm";
}
