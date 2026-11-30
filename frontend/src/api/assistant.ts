import { http } from "./http";
import type { ApiResponse, AssistantTurnResponse } from "../types/vehicle";

export interface AssistantTurnInput {
  message: string;
  sessionId?: string;
}

export async function sendAssistantTurn(
  input: AssistantTurnInput,
): Promise<AssistantTurnResponse> {
  const response = await http.post<ApiResponse<AssistantTurnResponse>>(
    "/assistant/turns",
    input,
    {
      headers: {
        "Idempotency-Key": `assistant-${crypto.randomUUID()}`,
      },
    },
  );
  return response.data.data;
}
