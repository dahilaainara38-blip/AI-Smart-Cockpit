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

const SUGGESTIONS = [
  "看看目的地天气，如果下雨就不放音乐了，空调开除湿",
  "把音量调到30",
  "帮我找附近的餐厅",
];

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
</script>

<template>
  <div class="mobile-assistant">
    <header class="assistant-heading">
      <div>
        <span>CABIN INTELLIGENCE</span>
        <h1>AI 座舱助手</h1>
      </div>
      <div class="assistant-orb" :class="{ working: pending }" aria-hidden="true">
        <i></i><i></i><i></i>
        <strong>AI</strong>
      </div>
    </header>

    <p class="assistant-status" aria-live="polite">
      <span></span>
      {{ statusCopy }}
      <small>{{ messages.length === 0 ? "等待首次请求" : interpreter }}</small>
    </p>

    <section
      ref="conversation"
      class="mobile-conversation"
      aria-label="助手对话"
      aria-live="polite"
    >
      <div v-if="messages.length === 0" class="assistant-empty">
        <p>
          直接说要调整什么。我会读取真实车辆状态，
          需要确认的操作会先停下来询问你。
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
          <span>{{ message.role === "user" ? "YOU" : "ASSISTANT" }}</span>
          <p>{{ message.text }}</p>
          <div v-if="message.cards?.length" class="mobile-domain-cards">
            <article
              v-for="card in message.cards"
              :key="`${message.id}-${card.type}`"
              :class="`domain-${card.type.toLowerCase()}`"
            >
              <span>{{ card.type }} · {{ card.status }}</span>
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
              {{ message.interpreter }} ·
              {{ message.commandCount && message.commandCount > 1
                ? `${message.commandCount} 个车辆动作`
                : message.toolName }}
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
      <span>需要你的许可</span>
      <strong>这些操作会改变车辆状态</strong>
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
          {{ pending ? "…" : "发送" }}
        </button>
      </div>
      <small>语音识别后请复核再发送 · 音频由后端语音服务处理</small>
    </form>
  </div>
</template>

<style scoped lang="scss">
.mobile-assistant {
  min-height: 100%;
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 10px 20px 22px;
}

.assistant-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 20px;
}

.assistant-heading span,
.assistant-status,
.mobile-message > span,
.mobile-message small,
.assistant-thinking,
.assistant-empty button,
.confirmation-card span,
.mobile-assistant-input label,
.mobile-assistant-input small {
  font-family: var(--font-data);
}

.assistant-heading > div:first-child > span {
  color: var(--mobile-muted);
  font-size: 0.55rem;
  letter-spacing: 0.12em;
}

.assistant-heading h1 {
  margin: 7px 0 0;
  font-family: var(--font-display);
  font-size: clamp(2.45rem, 12vw, 4rem);
  font-weight: 400;
  letter-spacing: -0.065em;
  line-height: 0.95;
}

.assistant-orb {
  position: relative;
  flex: 0 0 66px;
  width: 66px;
  height: 66px;
  display: grid;
  place-items: center;
  border: 1px solid rgb(142 224 193 / 28%);
  border-radius: 50%;
  color: var(--mobile-mint);
  background: radial-gradient(circle, rgb(142 224 193 / 11%), transparent 65%);
}

.assistant-orb::before,
.assistant-orb::after {
  position: absolute;
  inset: -7px;
  border: 1px solid rgb(142 224 193 / 9%);
  border-radius: 50%;
  content: "";
}

.assistant-orb::after {
  inset: -14px;
  border-color: rgb(142 224 193 / 5%);
}

.assistant-orb i {
  position: absolute;
  top: 50%;
  width: 2px;
  height: 7px;
  border-radius: 2px;
  background: currentColor;
}

.assistant-orb i:nth-child(1) {
  left: 24px;
  transform: translateY(-9px) rotate(-18deg);
}

.assistant-orb i:nth-child(2) {
  left: 31px;
  height: 13px;
  transform: translateY(-6px);
}

.assistant-orb i:nth-child(3) {
  left: 38px;
  transform: translateY(-9px) rotate(18deg);
}

.assistant-orb strong {
  margin-top: 21px;
  font-family: var(--font-data);
  font-size: 0.51rem;
  font-weight: 500;
}

.assistant-orb.working {
  animation: assistant-pulse 1.1s ease-in-out infinite;
}

.assistant-status {
  display: flex;
  gap: 7px;
  align-items: center;
  margin: -3px 0 0;
  color: var(--mobile-muted);
  font-size: 0.55rem;
}

.assistant-status > span {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--mobile-mint);
}

.assistant-status small {
  overflow: hidden;
  margin-left: auto;
  color: #5f7a76;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.mobile-conversation {
  min-height: 300px;
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 12px;
  overflow-y: auto;
  scrollbar-width: none;
}

.mobile-conversation::-webkit-scrollbar {
  display: none;
}

.assistant-empty {
  margin: auto 0;
  padding: 20px 0;
}

.assistant-empty p {
  max-width: 31ch;
  margin: 0 auto 24px;
  color: var(--mobile-muted);
  font-size: 0.8rem;
  line-height: 1.8;
  text-align: center;
}

.suggestion-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  justify-content: center;
}

.suggestion-list button {
  min-height: 40px;
  padding: 0 14px;
  border: 1px solid var(--mobile-line);
  border-radius: 999px;
  background: var(--mobile-surface);
  color: #a9beba;
  font: inherit;
  font-size: 0.62rem;
}

.mobile-message {
  max-width: 88%;
  display: flex;
  flex-direction: column;
  gap: 5px;
  padding: 12px 14px;
  border: 1px solid var(--mobile-line);
  border-radius: 16px 16px 16px 5px;
  background: var(--mobile-surface);
}

.mobile-message.user {
  align-self: flex-end;
  border-color: rgb(231 160 106 / 22%);
  border-radius: 16px 16px 5px;
  background: rgb(85 53 34 / 22%);
}

.mobile-message > span {
  color: var(--mobile-mint);
  font-size: 0.48rem;
  letter-spacing: 0.08em;
}

.mobile-message.user > span {
  color: var(--mobile-copper);
}

.mobile-message p {
  margin: 0;
  font-size: 0.8rem;
  line-height: 1.65;
}

.mobile-message:has(.mobile-domain-cards) {
  width: 100%;
  max-width: 100%;
}

.mobile-domain-cards {
  display: grid;
  gap: 8px;
  margin-top: 7px;
}

.mobile-domain-cards article {
  padding: 11px;
  border: 1px solid var(--mobile-line);
  border-radius: 12px;
  background: rgb(5 20 22 / 55%);
}

.mobile-domain-cards span {
  color: var(--mobile-mint);
  font-family: var(--font-data);
  font-size: 0.46rem;
  letter-spacing: 0.08em;
}

.mobile-domain-cards .domain-weather span,
.mobile-domain-cards .domain-music span {
  color: var(--mobile-copper);
}

.mobile-domain-cards strong {
  display: block;
  margin-top: 5px;
  font-size: 0.76rem;
  font-weight: 500;
}

.mobile-domain-cards p {
  margin-top: 4px;
  color: var(--mobile-muted);
  font-size: 0.68rem;
}

.mobile-domain-cards dl {
  display: grid;
  gap: 4px;
  margin: 8px 0 0;
  padding-top: 7px;
  border-top: 1px solid var(--mobile-line);
}

.mobile-domain-cards dl div {
  display: flex;
  justify-content: space-between;
  gap: 10px;
}

.mobile-domain-cards dt,
.mobile-domain-cards dd {
  margin: 0;
  color: var(--mobile-muted);
  font-family: var(--font-data);
  font-size: 0.49rem;
  line-height: 1.45;
}

.mobile-domain-cards dd {
  color: #b7cac6;
  text-align: right;
}

.mobile-message-footer small {
  color: var(--mobile-muted);
  font-size: 0.51rem;
  line-height: 1.5;
}

.mobile-message-footer {
  display: flex;
  gap: 8px;
  align-items: center;
  justify-content: space-between;
  margin-top: 2px;
}

.assistant-thinking {
  display: flex;
  gap: 5px;
  align-items: center;
  color: var(--mobile-muted);
  font-size: 0.55rem;
}

.assistant-thinking i {
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: var(--mobile-mint);
  animation: thinking-dot 1s ease-in-out infinite;
}

.assistant-thinking i:nth-child(2) {
  animation-delay: 0.13s;
}

.assistant-thinking i:nth-child(3) {
  margin-right: 5px;
  animation-delay: 0.26s;
}

.confirmation-card {
  display: flex;
  flex-direction: column;
  gap: 7px;
  padding: 14px;
  border: 1px solid rgb(231 160 106 / 28%);
  border-radius: 17px;
  background: rgb(85 53 34 / 18%);
}

.confirmation-card > span {
  color: var(--mobile-copper);
  font-size: 0.51rem;
  letter-spacing: 0.08em;
}

.confirmation-card > strong {
  font-size: 0.79rem;
  font-weight: 500;
}

.confirmation-card > div {
  display: grid;
  grid-template-columns: 1fr 1.4fr;
  gap: 8px;
  margin-top: 4px;
}

.confirmation-card button {
  min-height: 42px;
  border: 1px solid var(--mobile-line);
  border-radius: 12px;
  background: transparent;
  color: var(--mobile-muted);
}

.confirmation-card button:last-child {
  border-color: rgb(231 160 106 / 32%);
  color: var(--mobile-copper);
  background: rgb(231 160 106 / 7%);
}

.mobile-assistant-input {
  position: sticky;
  bottom: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding-top: 10px;
  background: linear-gradient(180deg, transparent, var(--mobile-bg) 18%);
}

.mobile-assistant-input label {
  color: var(--mobile-muted);
  font-size: 0.51rem;
  letter-spacing: 0.07em;
}

.mobile-assistant-input > div {
  display: grid;
  grid-template-columns: 1fr auto auto;
  gap: 8px;
  padding: 5px;
  border: 1px solid var(--mobile-line);
  border-radius: 16px;
  background: var(--mobile-surface);
}

.mobile-assistant-input input {
  min-width: 0;
  min-height: 42px;
  padding: 0 11px;
  border: 0;
  outline: 0;
  background: transparent;
  color: var(--mobile-ink);
  font: inherit;
  font-size: 0.8rem;
}

.mobile-assistant-input input::placeholder {
  color: #5f7774;
}

.mobile-assistant-input button {
  min-width: 64px;
  border: 0;
  border-radius: 11px;
  background: var(--mobile-mint);
  color: #09211a;
  font: inherit;
  font-size: 0.72rem;
  font-weight: 600;
}

.mobile-assistant-input button:disabled {
  background: #243432;
  color: #6f8884;
}

.mobile-assistant-input small {
  color: #5d7672;
  font-size: 0.48rem;
}

@keyframes thinking-dot {
  0%,
  100% {
    opacity: 0.25;
    transform: translateY(0);
  }
  50% {
    opacity: 1;
    transform: translateY(-2px);
  }
}

@keyframes assistant-pulse {
  0%,
  100% {
    box-shadow: 0 0 0 0 rgb(142 224 193 / 0%);
  }
  50% {
    box-shadow: 0 0 28px 3px rgb(142 224 193 / 14%);
  }
}
</style>
