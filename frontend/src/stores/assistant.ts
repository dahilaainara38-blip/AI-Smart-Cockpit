import { ref } from "vue";
import { defineStore } from "pinia";
import { sendAssistantTurn } from "../api/assistant";
import type { DomainCard } from "../types/vehicle";

export interface AssistantMessage {
  id: string;
  role: "user" | "assistant";
  text: string;
  toolName?: string;
  interpreter?:
    | "RULE_BASED"
    | "RULE_FAST"
    | "LLM"
    | "DEEPSEEK"
    | "DEEPSEEK_TOOL_CALL"
    | "DEEPSEEK_DYNAMIC"
    | "DEEPSEEK_CONVERSATION"
    | "DEEPSEEK_TOOL_CONFIRMATION"
    | "CONFIRMATION"
    | "DOMAIN_WORKFLOW"
    | "MEMORY_SERVICE";
  commandCount?: number;
  spokenText?: string;
  cards?: DomainCard[];
}

export const useAssistantStore = defineStore("assistant", () => {
  const messages = ref<AssistantMessage[]>([]);
  const sessionId = ref<string>();
  const pending = ref(false);
  const error = ref("");
  const interpreter = ref<
    | "RULE_BASED"
    | "RULE_FAST"
    | "LLM"
    | "DEEPSEEK"
    | "DEEPSEEK_TOOL_CALL"
    | "DEEPSEEK_DYNAMIC"
    | "DEEPSEEK_CONVERSATION"
    | "DEEPSEEK_TOOL_CONFIRMATION"
    | "CONFIRMATION"
    | "DOMAIN_WORKFLOW"
    | "MEMORY_SERVICE"
  >("RULE_BASED");
  const sessionState = ref<"IDLE" | "AWAITING_CONFIRMATION">("IDLE");

  async function send(text: string) {
    const normalized = text.trim();
    if (!normalized || pending.value) {
      return null;
    }

    messages.value.push({
      id: crypto.randomUUID(),
      role: "user",
      text: normalized,
    });
    pending.value = true;
    error.value = "";

    try {
      const response = await sendAssistantTurn({
        message: normalized,
        sessionId: sessionId.value,
      });
      sessionId.value = response.sessionId;
      interpreter.value = response.interpreter;
      sessionState.value = response.sessionState;
      messages.value.push({
        id: crypto.randomUUID(),
        role: "assistant",
        text: response.reply,
        toolName: response.toolName ?? undefined,
        interpreter: response.interpreter,
        commandCount: response.commands.length,
        spokenText: response.spokenText,
        cards: response.cards,
      });
      return response;
    } catch (requestError) {
      error.value = readError(requestError);
      messages.value.push({
        id: crypto.randomUUID(),
        role: "assistant",
        text: error.value,
      });
      return null;
    } finally {
      pending.value = false;
    }
  }

  return {
    messages,
    sessionId,
    pending,
    error,
    interpreter,
    sessionState,
    send,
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
  return "助手服务暂时不可用，请确认后端已经启动";
}
