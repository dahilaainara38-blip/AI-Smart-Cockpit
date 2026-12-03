import { http } from "./http";
import type { ApiResponse } from "../types/vehicle";

export interface MemoryValue {
  temperature?: number;
  unit?: string;
  enabled?: boolean;
  level?: number;
  style?: "BRIEF" | "DETAILED";
}

export interface MemoryItem {
  id: string;
  memoryKey:
    | "default_ac_temperature"
    | "preferred_seat_ventilation"
    | "assistant_response_style";
  value: MemoryValue;
  displayValue: string;
  source: "EXPLICIT" | "INFERRED";
  status: "PENDING" | "ACTIVE" | "REJECTED" | "EXPIRED";
  confidence: number;
  sourceSessionId: string | null;
  createdAt: string;
  updatedAt: string;
  expiresAt: string | null;
}

export interface MemoryCandidate {
  id: string;
  memoryKey: MemoryItem["memoryKey"];
  value: MemoryValue;
  displayValue: string;
  source: "EXPLICIT" | "INFERRED";
  status: "PENDING" | "APPROVED" | "REJECTED" | "SUPERSEDED";
  confidence: number;
  sourceSessionId: string | null;
  createdAt: string;
}

export interface MemorySettings {
  extractionEnabled: boolean;
  retrievalEnabled: boolean;
}

export async function fetchMemories(): Promise<MemoryItem[]> {
  const response =
    await http.get<ApiResponse<MemoryItem[]>>("/memories");
  return response.data.data;
}

export async function fetchPendingMemories(): Promise<MemoryCandidate[]> {
  const response =
    await http.get<ApiResponse<MemoryCandidate[]>>("/memories/pending");
  return response.data.data;
}

export async function confirmMemoryCandidate(
  id: string,
): Promise<MemoryItem> {
  const response = await http.post<ApiResponse<MemoryItem>>(
    `/memories/candidates/${id}/confirm`,
  );
  return response.data.data;
}

export async function rejectMemoryCandidate(id: string): Promise<void> {
  await http.post(`/memories/candidates/${id}/reject`);
}

export async function updateMemory(
  id: string,
  value: MemoryValue,
): Promise<MemoryItem> {
  const response = await http.put<ApiResponse<MemoryItem>>(
    `/memories/${id}`,
    value,
  );
  return response.data.data;
}

export async function deleteMemory(id: string): Promise<void> {
  await http.delete(`/memories/${id}`);
}

export async function fetchMemorySettings(): Promise<MemorySettings> {
  const response =
    await http.get<ApiResponse<MemorySettings>>("/memories/settings");
  return response.data.data;
}

export async function saveMemorySettings(
  settings: MemorySettings,
): Promise<MemorySettings> {
  const response = await http.put<ApiResponse<MemorySettings>>(
    "/memories/settings",
    settings,
  );
  return response.data.data;
}
