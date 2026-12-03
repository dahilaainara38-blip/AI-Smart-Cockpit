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
</script>

<template>
  <section class="assistant-stage" aria-label="AI 助手区域">
    <div class="stage-grid" aria-hidden="true"></div>
    <div class="stage-copy" :class="{ compact: messages.length > 0 }">
      <p class="stage-kicker">CABIN INTELLIGENCE / PHASE 01</p>
      <h2>{{ messages.length > 0 ? "文字助手" : "座舱已就绪" }}</h2>
      <p v-if="messages.length === 0" class="stage-description">
        车辆设备与 DeepSeek 已连接。可输入多设备指令，也可使用右侧面板手动控制。
      </p>
    </div>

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
          {{ message.role === "user" ? "YOU" : "ASSISTANT" }}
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
              <span>{{ card.type }}</span>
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
            {{ message.interpreter }} ·
            {{ message.commandCount && message.commandCount > 1
              ? `WORKFLOW / ${message.commandCount} COMMANDS`
              : `TOOL / ${message.toolName}` }}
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

    <div v-else class="assistant-presence" aria-hidden="true">
      <div class="presence-ring ring-one"></div>
      <div class="presence-ring ring-two"></div>
      <div class="presence-core">
        <span>AI</span>
      </div>
      <div class="waveform">
        <i
          v-for="bar in 13"
          :key="bar"
          :style="{
            height: `${4 + (bar % 5) * 3}px`,
            opacity: 0.18 + (bar % 4) * 0.07,
          }"
        ></i>
      </div>
    </div>

    <div
      v-if="sessionState === 'AWAITING_CONFIRMATION'"
      class="pending-cue"
    >
      <span>WAITING FOR YOU</span>
      <strong>回复“可以”执行，或回复“不用”取消</strong>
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
          ? "DEEPSEEK READY / 发送后显示实际解释来源"
          : interpreter === "DEEPSEEK_TOOL_CALL"
            ? "DEEPSEEK TOOL CALL / 已通过只读工具读取真实车辆状态"
          : interpreter === "DEEPSEEK_TOOL_CONFIRMATION"
            ? "DEEPSEEK TOOL CONFIRMATION / 写工具已暂停，等待您的许可"
          : interpreter === "DEEPSEEK_DYNAMIC"
            ? "DEEPSEEK DYNAMIC / 动态规划完成，未调用只读工具"
          : interpreter === "DEEPSEEK"
          ? "DEEPSEEK / 模型只负责意图解析，车辆权限与执行仍由后端校验"
          : interpreter === "CONFIRMATION"
            ? "CONFIRMATION / 使用上一轮待确认动作，未再次调用模型"
            : interpreter === "DOMAIN_WORKFLOW"
              ? "DOMAIN WORKFLOW / Java 已先查询业务域并完成条件分支"
            : interpreter === "MEMORY_SERVICE"
              ? "MEMORY SERVICE / 已读取或更新受控长期偏好"
            : "RULE_BASED / 当前为受控规则解释器" }}
      </span>
    </form>

    <div class="stage-footer">
      <span>ASSISTANT CHANNEL / {{ pending ? "WORKING" : "READY" }}</span>
      <span class="clock">{{ time }}</span>
    </div>
  </section>
</template>

<style scoped lang="scss">
.assistant-stage {
  position: relative;
  min-height: 0;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: clamp(24px, 3vw, 44px);
  border-top: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
  background:
    radial-gradient(circle at 50% 55%, rgb(91 167 163 / 12%), transparent 34%),
    linear-gradient(180deg, rgb(255 255 255 / 2%), transparent 65%);
  overflow: hidden;
}

.stage-grid {
  position: absolute;
  inset: 0;
  opacity: 0.23;
  background-image:
    linear-gradient(rgb(148 205 199 / 9%) 1px, transparent 1px),
    linear-gradient(90deg, rgb(148 205 199 / 9%) 1px, transparent 1px);
  background-size: 54px 54px;
  mask-image: linear-gradient(to bottom, transparent, #000 25%, transparent 90%);
}

.stage-copy,
.stage-footer,
.assistant-presence,
.conversation,
.assistant-input {
  position: relative;
  z-index: 1;
}

.pending-cue {
  position: relative;
  z-index: 1;
  display: flex;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
  padding: 10px 12px;
  border: 1px solid rgb(222 149 93 / 26%);
  border-radius: 4px;
  background: rgb(110 65 38 / 18%);
}

.pending-cue span,
.pending-cue strong {
  font-family: var(--font-data);
  font-size: 0.58rem;
  letter-spacing: 0.08em;
}

.pending-cue span {
  color: var(--copper);
}

.pending-cue strong {
  color: var(--text-secondary);
  font-weight: 500;
}

.stage-kicker,
.stage-footer {
  color: var(--text-muted);
  font-family: var(--font-data);
  font-size: 0.63rem;
  letter-spacing: 0.13em;
}

.stage-kicker {
  margin: 0 0 16px;
}

h2 {
  margin: 0;
  font-family: var(--font-display);
  font-size: clamp(2.5rem, 4.7vw, 5.5rem);
  font-weight: 400;
  letter-spacing: -0.06em;
  line-height: 0.98;
}

.stage-description {
  max-width: 34ch;
  margin: 18px 0 0;
  color: var(--text-secondary);
  font-size: clamp(0.77rem, 1vw, 0.95rem);
  line-height: 1.8;
}

.stage-copy.compact h2 {
  font-size: clamp(2rem, 3.2vw, 3.6rem);
}

.assistant-presence {
  align-self: center;
  display: grid;
  place-items: center;
  width: clamp(150px, 18vw, 240px);
  aspect-ratio: 1;
}

.presence-ring {
  position: absolute;
  border-radius: 50%;
}

.ring-one {
  inset: 0;
  border: 1px solid rgb(117 197 190 / 24%);
  background:
    radial-gradient(circle, transparent 57%, rgb(111 194 187 / 8%) 58%, transparent 60%),
    conic-gradient(from 40deg, transparent, rgb(110 194 186 / 28%), transparent 40%);
  animation: drift 18s linear infinite;
}

.ring-two {
  inset: 13%;
  border: 1px dashed rgb(222 157 103 / 32%);
  animation: drift 24s linear infinite reverse;
}

.presence-core {
  display: grid;
  place-items: center;
  width: 44%;
  aspect-ratio: 1;
  border: 1px solid rgb(146 211 204 / 22%);
  border-radius: 50%;
  background: rgb(8 28 31 / 72%);
  box-shadow: 0 0 44px rgb(100 182 176 / 11%);
}

.presence-core span {
  color: var(--ice);
  font-family: var(--font-display);
  font-size: clamp(1.4rem, 2.1vw, 2.5rem);
  letter-spacing: 0.02em;
}

.waveform {
  position: absolute;
  bottom: -13px;
  display: flex;
  align-items: center;
  gap: 3px;
  height: 26px;
}

.waveform i {
  width: 2px;
  border-radius: 2px;
  background: var(--ice);
}

.stage-footer {
  display: flex;
  justify-content: space-between;
}

.conversation {
  min-height: 0;
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 12px;
  margin: 16px 0;
  padding-right: 8px;
  overflow-y: auto;
  scrollbar-width: thin;
  scrollbar-color: var(--line-bright) transparent;
}

.message {
  max-width: 82%;
  padding: 13px 15px;
  border: 1px solid var(--line);
  border-radius: 4px 16px 16px;
  background: rgb(5 20 23 / 68%);
}

.message.user {
  align-self: flex-end;
  border-color: rgb(222 149 93 / 24%);
  border-radius: 16px 4px 16px 16px;
  background: rgb(97 59 36 / 24%);
}

.message-role,
.tool-call,
.interpreter-note {
  color: var(--text-muted);
  font-family: var(--font-data);
  font-size: 0.58rem;
  letter-spacing: 0.1em;
}

.message p {
  margin: 7px 0 0;
  color: var(--text-secondary);
  font-size: 0.82rem;
  line-height: 1.65;
}

.message:has(.domain-cards) {
  width: 100%;
  max-width: 100%;
}

.domain-cards {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(142px, 1fr));
  gap: 8px;
  margin-top: 11px;
}

.domain-card {
  min-width: 0;
  padding: 11px;
  border: 1px solid rgb(131 199 193 / 18%);
  border-radius: 3px 12px 12px;
  background:
    linear-gradient(145deg, rgb(131 199 193 / 5%), transparent 60%),
    rgb(4 18 20 / 72%);
}

.domain-card header {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  color: var(--text-muted);
  font-family: var(--font-data);
  font-size: 0.48rem;
  letter-spacing: 0.08em;
}

.domain-card header b {
  color: var(--ice);
  font-weight: 500;
}

.domain-card > strong {
  display: block;
  margin-top: 9px;
  color: var(--text-primary);
  font-size: 0.78rem;
  font-weight: 500;
}

.domain-card > p {
  margin: 5px 0 0;
  color: var(--text-muted);
  font-size: 0.65rem;
  line-height: 1.5;
}

.domain-card dl {
  display: grid;
  gap: 5px;
  margin: 10px 0 0;
  padding-top: 8px;
  border-top: 1px solid var(--line);
}

.domain-card dl div {
  display: flex;
  justify-content: space-between;
  gap: 8px;
}

.domain-card dt,
.domain-card dd {
  margin: 0;
  font-family: var(--font-data);
  font-size: 0.51rem;
  line-height: 1.4;
}

.domain-card dt {
  color: var(--text-muted);
}

.domain-card dd {
  color: var(--text-secondary);
  text-align: right;
}

.domain-weather header b {
  color: var(--copper);
}

.domain-music header b {
  color: #b7a0e8;
}

.domain-restaurants header b {
  color: var(--mint);
}

.tool-call {
  color: var(--ice);
}

.message-footer {
  display: flex;
  gap: 9px;
  align-items: center;
  justify-content: space-between;
  margin-top: 9px;
}

.thinking {
  display: flex;
  align-items: center;
  gap: 5px;
  color: var(--text-muted);
  font-family: var(--font-data);
  font-size: 0.61rem;
  letter-spacing: 0.08em;
}

.thinking i {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: var(--ice);
  animation: blink 1.1s ease-in-out infinite;
}

.thinking i:nth-child(2) {
  animation-delay: 0.14s;
}

.thinking i:nth-child(3) {
  animation-delay: 0.28s;
}

.thinking span {
  margin-left: 6px;
}

.assistant-input {
  padding-top: 14px;
  border-top: 1px solid var(--line);
}

.assistant-input label {
  display: block;
  margin-bottom: 9px;
  color: var(--text-muted);
  font-family: var(--font-data);
  font-size: 0.6rem;
  letter-spacing: 0.09em;
}

.input-line {
  display: grid;
  grid-template-columns: 1fr auto auto;
  gap: 8px;
  border-bottom: 1px solid var(--line-bright);
}

.input-line input {
  min-width: 0;
  padding: 11px 0;
  border: 0;
  outline: 0;
  background: transparent;
  color: var(--text-primary);
  font: inherit;
  font-size: 0.9rem;
}

.input-line input::placeholder {
  color: #58716e;
}

.input-line button {
  align-self: center;
  padding: 8px 15px;
  border: 1px solid var(--copper);
  border-radius: 999px;
  background: transparent;
  color: var(--copper);
  font-size: 0.72rem;
  cursor: pointer;
}

.input-line button:disabled {
  cursor: not-allowed;
  opacity: 0.4;
}

.interpreter-note {
  display: block;
  margin-top: 8px;
  font-size: 0.54rem;
}

.clock {
  color: var(--text-primary);
  font-size: 0.76rem;
}

@keyframes drift {
  to {
    transform: rotate(360deg);
  }
}

@keyframes blink {
  50% {
    opacity: 0.2;
    transform: translateY(-2px);
  }
}

@media (max-width: 900px) {
  .assistant-stage {
    min-height: 540px;
    padding: 28px 24px;
  }

  .message {
    max-width: 92%;
  }
}

@media (prefers-reduced-motion: reduce) {
  .presence-ring,
  .thinking i {
    animation: none;
  }
}
</style>
