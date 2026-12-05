<script setup lang="ts">
import { computed, nextTick, ref } from "vue";
import { storeToRefs } from "pinia";
import VoiceMicButton from "../../components/voice/VoiceMicButton.vue";
import VoiceSpeakButton from "../../components/voice/VoiceSpeakButton.vue";
import { useAssistantStore } from "../../stores/assistant";
import { useVehicleStore } from "../../stores/vehicle";
import { useVoiceStore } from "../../stores/voice";

const assistantStore = useAssistantStore();
const vehicleStore = useVehicleStore();
const voiceStore = useVoiceStore();
const {
  interpreter,
  messages,
  pending,
  sessionState,
} = storeToRefs(assistantStore);
const input = ref("");
const inputWasVoice = ref(false);
const conversation = ref<HTMLElement>();

const SUGGESTIONS = ["看看天气并除湿", "把音量调到30", "帮我找附近的餐厅"];

const statusCopy = computed(() => {
  if (pending.value) {
    return "正在读取意图与车辆状态";
  }
  if (sessionState.value === "AWAITING_CONFIRMATION") {
    return "等待你确认车辆操作";
  }
  return "助手在线，可以随时发出指令";
});

async function submitMessage(text = input.value) {
  if (pending.value) {
    return;
  }
  const shouldSpeakReply = inputWasVoice.value && text === input.value;
  input.value = "";
  inputWasVoice.value = false;
  const response = await assistantStore.send(text);
  if (response) {
    const completedCommand = [...response.commands]
      .reverse()
      .find((command) => command.status === "SUCCEEDED" && command.state);
    if (completedCommand) {
      vehicleStore.acceptCommand(completedCommand);
    }
    if (shouldSpeakReply) {
      void voiceStore.speak(response.spokenText || response.reply);
    }
  }
  await nextTick();
  conversation.value?.scrollTo({
    top: conversation.value.scrollHeight,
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
  <div class="mobile-assistant">
    <header class="assistant-heading">
      <div>
        <h1>AI 座舱助手</h1>
        <p>{{ statusCopy }}</p>
      </div>
      <span class="assistant-state">
        {{ messages.length === 0 ? "等待首次请求" : interpreterLabel(interpreter) }}
      </span>
    </header>

    <section
      ref="conversation"
      class="mobile-conversation"
      aria-label="助手对话"
      aria-live="polite"
    >
      <div v-if="messages.length === 0" class="assistant-empty">
        <h2>直接说，哪里需要调整</h2>
        <p>
          我会读取真实车辆状态。需要确认的操作会先停下来询问你。
        </p>
        <div class="suggestion-list">
          <button
            v-for="suggestion in SUGGESTIONS"
            :key="suggestion"
            type="button"
            @click="submitMessage(suggestion)"
          >
            {{ suggestion }}
          </button>
        </div>
      </div>

      <template v-else>
        <article
          v-for="message in messages"
          :key="message.id"
          class="mobile-message"
          :class="message.role"
        >
          <span>{{ message.role === "user" ? "你" : "助手" }}</span>
          <p>{{ message.text }}</p>
          <div v-if="message.cards?.length" class="mobile-domain-cards">
            <article
              v-for="card in message.cards"
              :key="`${message.id}-${card.type}`"
              :class="`domain-${card.type.toLowerCase()}`"
            >
              <span>{{ cardTypeLabel(card.type) }}</span>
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
          <div class="mobile-message-footer">
            <small v-if="message.toolName">
              {{
                message.commandCount && message.commandCount > 1
                  ? `工作流执行 ${message.commandCount} 项车辆操作`
                  : `通过 ${interpreterLabel(message.interpreter ?? "RULE_BASED")} 完成`
              }}
            </small>
            <VoiceSpeakButton
              v-if="message.role === 'assistant'"
              :text="message.spokenText || message.text"
            />
          </div>
        </article>

        <div v-if="pending" class="assistant-thinking">
          <i></i><i></i><i></i>
          <span>正在理解并执行</span>
        </div>
      </template>
    </section>

    <section
      v-if="sessionState === 'AWAITING_CONFIRMATION'"
      class="confirmation-card"
    >
      <strong>这一步会改变车辆状态</strong>
      <p>确认后才会执行，也可以直接取消。</p>
      <div>
        <button type="button" :disabled="pending" @click="submitMessage('不用')">
          不用
        </button>
        <button type="button" :disabled="pending" @click="submitMessage('可以')">
          可以，执行
        </button>
      </div>
    </section>

    <form class="mobile-assistant-input" @submit.prevent="submitMessage()">
      <label for="mobile-assistant-message">告诉座舱你要做什么</label>
      <div>
        <input
          id="mobile-assistant-message"
          v-model="input"
          maxlength="500"
          autocomplete="off"
          placeholder="例如：我有点热"
          :disabled="pending"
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
      <small>语音识别后请复核再发送。音频由后端语音服务处理。</small>
    </form>
  </div>
</template>

<style scoped lang="scss">
/* Hallmark · dismissed F7 · repeated quiet surfaces group controls by task without decorative nesting */
/* Hallmark · dropped "11:09" · replaced by a live clock, not a fixed figure */
.mobile-assistant {
  min-height: 100%;
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
  padding: var(--space-sm) var(--space-md) var(--space-lg);
}

.assistant-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--space-md);
}

.assistant-heading h1 {
  font-family: var(--font-display);
  font-size: var(--text-display-s);
  font-weight: 400;
  line-height: 1;
  text-wrap: balance;
}

.assistant-heading p {
  margin-top: var(--space-xs);
  color: var(--color-muted);
  font-size: var(--text-sm);
}

.assistant-state {
  max-width: 42%;
  color: var(--color-accent);
  font-size: var(--text-xs);
  text-align: right;
}

.mobile-conversation {
  min-height: 300px;
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: var(--space-sm);
  overflow-y: auto;
  scrollbar-width: thin;
  scrollbar-color: var(--color-rule-2) transparent;
}

.assistant-empty {
  margin: var(--space-lg) 0 0;
  padding-block: var(--space-lg);
}

.assistant-empty h2 {
  font-family: var(--font-body);
  font-size: var(--text-xl);
  font-weight: 500;
  text-align: left;
  text-wrap: balance;
}

.assistant-empty p {
  max-width: 42ch;
  margin-top: var(--space-sm);
  color: var(--color-muted);
  font-size: var(--text-sm);
  line-height: 1.65;
}

.suggestion-list {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-xs);
  margin-top: var(--space-lg);
}

.suggestion-list button {
  min-height: var(--hit-target);
  padding: var(--space-xs) var(--space-md);
  border: 1px solid var(--color-rule-2);
  border-radius: var(--radius-pill);
  background: var(--color-paper-2);
  color: var(--color-ink-2);
  font: inherit;
  font-size: var(--text-sm);
  text-align: left;
}

.suggestion-list button:hover {
  background: var(--color-paper-3);
  color: var(--color-ink);
}

.mobile-message {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
  padding-block: var(--space-md);
  border-top: 1px solid var(--color-rule);
}

.mobile-message:first-child {
  border-top: 0;
}

.mobile-message.user {
  padding-inline-start: var(--space-lg);
}

.mobile-message > span {
  color: var(--color-accent);
  font-size: var(--text-xs);
}

.mobile-message.user > span {
  color: var(--color-accent-2);
}

.mobile-message p {
  color: var(--color-ink-2);
  font-size: var(--text-sm);
  line-height: 1.65;
}

.mobile-domain-cards {
  display: grid;
  gap: var(--space-sm);
  margin-top: var(--space-xs);
}

.mobile-domain-cards article {
  padding: var(--space-md);
  border-radius: var(--radius-card);
  background: var(--color-paper-2);
}

.mobile-domain-cards span {
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.mobile-domain-cards .domain-weather span,
.mobile-domain-cards .domain-music span {
  color: var(--color-accent);
}

.mobile-domain-cards strong {
  display: block;
  margin-top: var(--space-xs);
  font-size: var(--text-sm);
  font-weight: 500;
}

.mobile-domain-cards p {
  margin-top: var(--space-xs);
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.mobile-domain-cards dl {
  display: grid;
  gap: var(--space-xs);
  margin: var(--space-sm) 0 0;
  padding-top: var(--space-sm);
  border-top: 1px solid var(--color-rule);
}

.mobile-domain-cards dl div {
  display: flex;
  justify-content: space-between;
  gap: var(--space-sm);
}

.mobile-domain-cards dt,
.mobile-domain-cards dd {
  margin: 0;
  font-size: var(--text-xs);
}

.mobile-domain-cards dt {
  color: var(--color-muted);
}

.mobile-domain-cards dd {
  color: var(--color-ink-2);
  text-align: right;
}

.mobile-message-footer {
  min-height: var(--control-height);
  display: flex;
  gap: var(--space-sm);
  align-items: center;
  justify-content: space-between;
}

.mobile-message-footer small {
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.assistant-thinking {
  display: flex;
  align-items: center;
  gap: var(--space-xs);
  color: var(--color-muted);
  font-size: var(--text-sm);
}

.assistant-thinking i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--color-accent);
  animation: thinking-dot 1s var(--ease-in-out) infinite;
}

.assistant-thinking i:nth-child(2) {
  animation-delay: 0.14s;
}

.assistant-thinking i:nth-child(3) {
  animation-delay: 0.28s;
}

.confirmation-card {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
  padding: var(--space-md);
  border: 1px solid var(--color-accent);
  border-radius: var(--radius-card);
  background: var(--warning-surface);
}

.confirmation-card strong {
  color: var(--color-ink);
  font-size: var(--text-sm);
  font-weight: 500;
}

.confirmation-card p {
  color: var(--color-ink-2);
  font-size: var(--text-xs);
}

.confirmation-card > div {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-xs);
  margin-top: var(--space-xs);
}

.confirmation-card button {
  min-height: var(--hit-target);
  border: 1px solid var(--color-rule-2);
  border-radius: var(--radius-pill);
  background: transparent;
  color: var(--color-ink);
  font-size: var(--text-sm);
}

.confirmation-card button:last-child {
  border-color: var(--color-accent);
  background: transparent;
  color: var(--color-accent);
}

.confirmation-card button:disabled {
  border-color: var(--color-rule);
  background: var(--color-paper-2);
  color: var(--color-muted);
  cursor: not-allowed;
  opacity: 0.55;
}

.mobile-assistant-input {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
  padding-top: var(--space-md);
  border-top: 1px solid var(--color-rule);
}

.mobile-assistant-input label {
  color: var(--color-ink-2);
  font-size: var(--text-sm);
}

.mobile-assistant-input > div {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto auto;
  gap: var(--space-xs);
  align-items: center;
}

.mobile-assistant-input input {
  min-width: 0;
  min-height: var(--hit-target);
  padding-inline: var(--space-md);
  border: 1px solid var(--color-muted);
  border-radius: var(--radius-card);
  outline: 2px solid transparent;
  outline-offset: -3px;
  background: var(--color-paper-2);
  color: var(--color-ink);
  font-size: var(--text-md);
}

.mobile-assistant-input input:hover:not(:disabled) {
  background: var(--color-paper-3);
}

.mobile-assistant-input input:focus-visible {
  outline-color: var(--color-focus);
}

.mobile-assistant-input input:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}

.mobile-assistant-input button[type="submit"] {
  min-height: var(--hit-target);
  padding-inline: var(--space-md);
  border: 1px solid var(--color-accent);
  border-radius: var(--radius-pill);
  background: var(--color-accent);
  color: var(--color-accent-ink);
  font-size: var(--text-sm);
  font-weight: 500;
  white-space: nowrap;
}

.mobile-assistant-input button[type="submit"]:disabled {
  border-color: var(--color-rule-2);
  background: var(--color-paper-3);
  color: var(--color-muted);
  cursor: not-allowed;
  opacity: 0.55;
}

.mobile-assistant-input > small {
  color: var(--color-muted);
  font-size: var(--text-xs);
  line-height: 1.5;
}

@keyframes thinking-dot {
  50% {
    opacity: 0.25;
    transform: translateY(-2px);
  }
}

@media (prefers-reduced-motion: reduce) {
  .assistant-thinking i {
    animation: none;
  }
}
</style>
