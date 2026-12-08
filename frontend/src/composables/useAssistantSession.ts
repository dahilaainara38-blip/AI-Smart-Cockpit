import { nextTick, ref, type Ref } from "vue";
import { storeToRefs } from "pinia";
import { useAssistantStore } from "../stores/assistant";
import { useVehicleStore } from "../stores/vehicle";
import { useVoiceStore } from "../stores/voice";

const INTERPRETER_LABELS: Record<string, string> = {
  RULE_BASED: "规则解析",
  RULE_FAST: "高频快路径",
  LLM: "模型解析",
  DEEPSEEK: "DeepSeek",
  DEEPSEEK_TOOL_CALL: "DeepSeek 工具调用",
  DEEPSEEK_DYNAMIC: "DeepSeek 动态规划",
  DEEPSEEK_CONVERSATION: "DeepSeek 对话建议",
  DEEPSEEK_TOOL_CONFIRMATION: "等待确认",
  CONFIRMATION: "确认执行",
  DOMAIN_WORKFLOW: "跨域工作流",
  MEMORY_SERVICE: "记忆服务",
};

const CARD_TYPE_LABELS: Record<string, string> = {
  WEATHER: "天气",
  MUSIC: "音乐",
  RESTAURANTS: "附近餐厅",
};

export function useAssistantSession(
  scrollTarget?: Ref<HTMLElement | undefined>,
) {
  const assistantStore = useAssistantStore();
  const vehicleStore = useVehicleStore();
  const voiceStore = useVoiceStore();
  const { interpreter, messages, pending, sessionState } =
    storeToRefs(assistantStore);
  const input = ref("");

  async function submitMessage(text = input.value) {
    if (pending.value) {
      return null;
    }
    const normalized = text.trim();
    if (!normalized) {
      return null;
    }
    input.value = "";
    const response = await assistantStore.send(normalized);
    if (response) {
      const completedCommand = [...response.commands]
        .reverse()
        .find((command) => command.status === "SUCCEEDED" && command.state);
      if (completedCommand) {
        vehicleStore.acceptCommand(completedCommand);
      } else if (
        response.command?.status === "SUCCEEDED" &&
        response.command.state
      ) {
        vehicleStore.acceptCommand(response.command);
      }
      void voiceStore.speak(response.spokenText || response.reply);
    }
    await nextTick();
    scrollTarget?.value?.scrollTo({
      top: scrollTarget.value.scrollHeight,
      behavior: "smooth",
    });
    return response;
  }

  function acceptVoiceTranscript(transcript: string) {
    if (pending.value) {
      return;
    }
    input.value = transcript;
    void nextTick().then(() => submitMessage());
  }

  function acceptVoicePartial(transcript: string) {
    input.value = transcript;
  }

  function interpreterLabel(source: string): string {
    return INTERPRETER_LABELS[source] ?? source;
  }

  function cardTypeLabel(type: string): string {
    return CARD_TYPE_LABELS[type] ?? type;
  }

  return {
    input,
    messages,
    pending,
    interpreter,
    sessionState,
    submitMessage,
    acceptVoiceTranscript,
    acceptVoicePartial,
    interpreterLabel,
    cardTypeLabel,
  };
}
