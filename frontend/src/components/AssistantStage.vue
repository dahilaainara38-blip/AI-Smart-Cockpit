<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from "vue";
import { storeToRefs } from "pinia";
import { useAssistantStore } from "../stores/assistant";
import { useVehicleStore } from "../stores/vehicle";
import { useVoiceStore } from "../stores/voice";
import VoiceMicButton from "./voice/VoiceMicButton.vue";
import VoiceSpeakButton from "./voice/VoiceSpeakButton.vue";

const assistantStore = useAssistantStore();
const vehicleStore = useVehicleStore();
const voiceStore = useVoiceStore();
const {
  messages,
  pending,
  interpreter,
  sessionState,
} = storeToRefs(assistantStore);

const now = ref(new Date());
const input = ref("");
const inputWasVoice = ref(false);
const messagePanel = ref<HTMLElement>();
let timer: number | undefined;

const time = computed(() =>
  new Intl.DateTimeFormat("zh-CN", {
    hour: "2-digit",
    minute: "2-digit",
    hour12: false,
  }).format(now.value),
);

onMounted(() => {
  timer = window.setInterval(() => {
    now.value = new Date();
  }, 30_000);
});

onBeforeUnmount(() => {
  if (timer) {
    window.clearInterval(timer);
  }
});

async function submitMessage() {
  const text = input.value;
  const shouldSpeakReply = inputWasVoice.value;
  input.value = "";
  inputWasVoice.value = false;
  const response = await assistantStore.send(text);
  if (response?.command?.status === "SUCCEEDED") {
    vehicleStore.acceptCommand(response.command);
  }
  if (response && shouldSpeakReply) {
    void voiceStore.speak(response.spokenText || response.reply);
  }
  await nextTick();
  messagePanel.value?.scrollTo({
    top: messagePanel.value.scrollHeight,
    behavior: "smooth",
  });
}

function acceptVoiceTranscript(transcript: string) {
  input.value = transcript;
  inputWasVoice.value = true;
  void nextTick().then(() => submitMessage());
}

function acceptVoicePartial(transcript: string) {
  input.value = transcript;
  inputWasVoice.value = true;
}

function markTypedInput() {
  inputWasVoice.value = false;
}

function interpreterLabel(source: string) {
  return (
    {
      RULE_BASED: "规则解析",
      RULE_FAST: "高频快路径",
      LLM: "模型解析",
      DEEPSEEK: "DeepSeek",
      DEEPSEEK_TOOL_CALL: "DeepSeek 工具调用",
      DEEPSEEK_DYNAMIC: "DeepSeek 动态规划",
      DEEPSEEK_TOOL_CONFIRMATION: "等待确认",
      CONFIRMATION: "确认执行",
      DOMAIN_WORKFLOW: "跨域工作流",
      MEMORY_SERVICE: "记忆服务",
    }[source] ?? source
  );
}

function cardTypeLabel(type: string) {
  return (
    {
      WEATHER: "天气",
      MUSIC: "音乐",
      RESTAURANTS: "附近餐厅",
    }[type] ?? type
  );
}
</script>

<template>
  <section class="assistant-stage" aria-label="AI 助手区域">
    <div class="stage-heading">
      <h2>{{ messages.length > 0 ? "座舱助手" : "座舱已就绪" }}</h2>
      <span class="stage-status" role="status">
        {{ pending ? "正在处理" : "等待指令" }}
      </span>
    </div>

    <p v-if="messages.length === 0" class="stage-description">
      直接说出要调整的内容。需要确认的车辆操作会先停下来询问你。
    </p>

    <div
      v-if="messages.length > 0"
      ref="messagePanel"
      class="conversation"
      aria-live="polite"
    >
      <article
        v-for="message in messages.slice(-6)"
        :key="message.id"
        class="message"
        :class="message.role"
      >
        <span class="message-role">
          {{ message.role === "user" ? "你" : "助手" }}
        </span>
        <p>{{ message.text }}</p>
        <div v-if="message.cards?.length" class="domain-cards">
          <article
            v-for="card in message.cards"
            :key="`${message.id}-${card.type}`"
            class="domain-card"
            :class="`domain-${card.type.toLowerCase()}`"
          >
            <header>
              <span>{{ cardTypeLabel(card.type) }}</span>
              <b>{{ card.status }}</b>
            </header>
            <strong>{{ card.title }}</strong>
            <p>{{ card.summary }}</p>
            <dl>
              <div v-for="item in card.items" :key="item.label">
                <dt>{{ item.label }}</dt>
                <dd>{{ item.value }}</dd>
              </div>
            </dl>
          </article>
        </div>
        <div class="message-footer">
          <span v-if="message.toolName" class="tool-call">
            {{
              message.commandCount && message.commandCount > 1
                ? `工作流执行 ${message.commandCount} 项车辆操作`
                : `通过 ${interpreterLabel(message.interpreter ?? "RULE_BASED")} 完成`
            }}
          </span>
          <VoiceSpeakButton
            v-if="message.role === 'assistant'"
            :text="message.spokenText || message.text"
          />
        </div>
      </article>
      <div v-if="pending" class="thinking">
        <i></i><i></i><i></i>
        <span>正在理解并执行</span>
      </div>
    </div>

    <div
      v-if="sessionState === 'AWAITING_CONFIRMATION'"
      class="pending-cue"
      role="status"
    >
      <strong>这一步会改变车辆状态</strong>
      <span>回复“可以”执行，或回复“不用”取消</span>
    </div>

    <form class="assistant-input" @submit.prevent="submitMessage">
      <label for="assistant-message">告诉座舱你要做什么</label>
      <div class="input-line">
        <input
          id="assistant-message"
          v-model="input"
          :disabled="pending"
          maxlength="500"
          autocomplete="off"
          placeholder="例如：看看天气，下雨就开除湿"
          @input="markTypedInput"
        />
        <VoiceMicButton
          :disabled="pending"
          @partial="acceptVoicePartial"
          @transcript="acceptVoiceTranscript"
        />
        <button type="submit" :disabled="pending || !input.trim()">
          {{ pending ? "执行中" : "发送" }}
        </button>
      </div>
      <span class="interpreter-note">
        {{ messages.length === 0
          ? "输入或语音都可以开始。发送后会显示实际解释来源。"
          : interpreter === "DEEPSEEK_TOOL_CONFIRMATION"
            ? "模型已准备车辆操作，等待你的确认。"
            : interpreter === "DEEPSEEK_TOOL_CALL"
              ? "本轮通过只读工具读取了真实车辆状态。"
              : `本轮由${interpreterLabel(interpreter)}处理。` }}
      </span>
    </form>

    <div class="stage-footer">
      <span>{{ pending ? "助手处理中" : "语音与文字助手可用" }}</span>
      <time class="clock">{{ time }}</time>
    </div>
  </section>
</template>

<style scoped lang="scss">
.assistant-stage {
  position: relative;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
  padding: var(--space-lg);
  border-radius: var(--radius-card);
  background: var(--color-paper-2);
  overflow: clip;
}

.stage-heading {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: var(--space-md);
}

h2 {
  font-family: var(--font-display);
  font-size: clamp(2.5rem, 4vw, 4.5rem);
  font-weight: 400;
  line-height: 0.98;
  text-wrap: balance;
}

.stage-status {
  min-height: var(--control-height);
  display: inline-flex;
  align-items: center;
  padding-inline: var(--space-sm);
  border: 1px solid var(--color-rule-2);
  border-radius: var(--radius-pill);
  color: var(--color-muted);
  font-size: var(--text-xs);
  white-space: nowrap;
}

.stage-description {
  max-width: 42ch;
  color: var(--color-ink-2);
  font-size: var(--text-md);
  line-height: 1.65;
}

.conversation {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
  margin-inline-end: calc(var(--space-xs) * -1);
  padding-inline-end: var(--space-xs);
  overflow-y: auto;
  scrollbar-width: thin;
  scrollbar-color: var(--color-rule-2) transparent;
}

.message {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
  padding-block: var(--space-md);
  border-top: 1px solid var(--color-rule);
}

.message:first-child {
  border-top: 0;
}

.message.user {
  padding-inline-start: var(--space-lg);
}

.message-role {
  color: var(--color-accent);
  font-size: var(--text-xs);
}

.message.user .message-role {
  color: var(--color-accent-2);
}

.message p {
  color: var(--color-ink-2);
  font-size: var(--text-md);
  line-height: 1.65;
}

.domain-cards {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
  gap: var(--space-sm);
  margin-top: var(--space-xs);
}

.domain-card {
  min-width: 0;
  padding: var(--space-md);
  border-radius: var(--radius-card);
  background: var(--color-paper-3);
}

.domain-card header {
  display: flex;
  justify-content: space-between;
  gap: var(--space-sm);
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.domain-card header b {
  color: var(--color-live);
  font-weight: 500;
}

.domain-card > strong {
  display: block;
  margin-top: var(--space-xs);
  color: var(--color-ink);
  font-size: var(--text-md);
  font-weight: 500;
}

.domain-card > p {
  margin-top: var(--space-xs);
  color: var(--color-muted);
  font-size: var(--text-sm);
  line-height: 1.55;
}

.domain-card dl {
  display: grid;
  gap: var(--space-xs);
  margin: var(--space-sm) 0 0;
  padding-top: var(--space-sm);
  border-top: 1px solid var(--color-rule);
}

.domain-card dl div {
  display: flex;
  justify-content: space-between;
  gap: var(--space-sm);
}

.domain-card dt,
.domain-card dd {
  margin: 0;
  font-size: var(--text-xs);
  line-height: 1.45;
}

.domain-card dt {
  color: var(--color-muted);
}

.domain-card dd {
  color: var(--color-ink-2);
  text-align: right;
}

.domain-weather header b,
.domain-music header b {
  color: var(--color-accent);
}

.tool-call {
  color: var(--color-muted);
}

.message-footer {
  display: flex;
  gap: var(--space-sm);
  align-items: center;
  justify-content: space-between;
  min-height: var(--control-height);
}

.message-footer > span {
  font-size: var(--text-xs);
}

.thinking {
  display: flex;
  align-items: center;
  gap: var(--space-xs);
  color: var(--color-muted);
  font-size: var(--text-sm);
}

.thinking i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--color-accent);
  animation: blink 1.1s var(--ease-in-out) infinite;
}

.thinking i:nth-child(2) {
  animation-delay: 0.14s;
}

.thinking i:nth-child(3) {
  animation-delay: 0.28s;
}

.thinking span {
  margin-left: var(--space-xs);
}

.pending-cue {
  display: flex;
  justify-content: space-between;
  gap: var(--space-md);
  padding: var(--space-md);
  border: 1px solid var(--color-accent);
  border-radius: var(--radius-card);
  background: var(--warning-surface);
}

.pending-cue strong,
.pending-cue span {
  font-size: var(--text-sm);
}

.pending-cue strong {
  color: var(--color-ink);
  font-weight: 500;
}

.pending-cue span {
  color: var(--color-ink-2);
}

.assistant-input {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
  padding-top: var(--space-md);
  border-top: 1px solid var(--color-rule);
}

.assistant-input label {
  color: var(--color-ink-2);
  font-size: var(--text-sm);
}

.input-line {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto auto;
  gap: var(--space-xs);
  align-items: center;
}

.input-line input {
  min-width: 0;
  min-height: var(--hit-target);
  padding-inline: var(--space-md);
  border: 1px solid var(--color-muted);
  border-radius: var(--radius-card);
  outline: 2px solid transparent;
  outline-offset: -3px;
  background: var(--color-paper);
  color: var(--color-ink);
  font-size: var(--text-md);
}

.input-line input:hover:not(:disabled) {
  background: var(--color-paper-3);
}

.input-line input:focus-visible {
  outline-color: var(--color-focus);
}

.input-line input:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.input-line button {
  min-height: var(--hit-target);
  padding-inline: var(--space-lg);
  border: 1px solid var(--color-accent);
  border-radius: var(--radius-pill);
  background: var(--color-accent);
  color: var(--color-accent-ink);
  font-weight: 500;
  white-space: nowrap;
}

.input-line button:hover:not(:disabled) {
  background: color-mix(in oklab, var(--color-accent) 84%, var(--color-ink));
}

.input-line button:disabled {
  border-color: var(--color-rule-2);
  background: var(--color-paper-3);
  color: var(--color-muted);
  cursor: not-allowed;
  opacity: 0.55;
}

button:active:not(:disabled) {
  transform: translateY(1px);
}

.interpreter-note {
  color: var(--color-muted);
  font-size: var(--text-xs);
  line-height: 1.5;
}

.stage-footer {
  display: flex;
  justify-content: space-between;
  gap: var(--space-md);
  margin-top: auto;
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.clock {
  color: var(--color-ink-2);
  font-family: var(--font-outlier);
  font-variant-numeric: tabular-nums;
}

@keyframes blink {
  50% {
    opacity: 0.25;
    transform: translateY(-2px);
  }
}

@media (max-width: 900px) {
  .assistant-stage {
    min-height: 540px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .thinking i {
    animation: none;
  }
}
</style>
