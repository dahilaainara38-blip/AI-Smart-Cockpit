<script setup lang="ts">
import { computed, onBeforeUnmount, watch } from "vue";
import { storeToRefs } from "pinia";
import { useVoiceStore } from "../../stores/voice";

const props = withDefaults(
  defineProps<{
    disabled?: boolean;
    compact?: boolean;
  }>(),
  {
    disabled: false,
    compact: true,
  },
);

const emit = defineEmits<{
  partial: [text: string];
  transcript: [text: string];
}>();

const voiceStore = useVoiceStore();
const {
  elapsedSeconds,
  completedUtterance,
  error,
  partialTranscript,
  recording,
  recordingSupported,
  speaking,
  transcribing,
} = storeToRefs(voiceStore);

const label = computed(() => {
  if (transcribing.value) {
    return "正在完成实时识别";
  }
  if (recording.value) {
    return `正在聆听，已录制 ${elapsedSeconds.value} 秒`;
  }
  return "实时语音输入";
});

async function toggleRecording() {
  if (props.disabled || transcribing.value || !recordingSupported.value) {
    return;
  }
  if (!recording.value) {
    voiceStore.cancelSpeech();
    await voiceStore.startRecording();
    return;
  }
  voiceStore.stopRecording();
}

watch(partialTranscript, (text) => {
  if (text) {
    emit("partial", text);
  }
});

watch(completedUtterance, (utterance, previous) => {
  if (utterance && utterance.id !== previous?.id) {
    emit("transcript", utterance.text);
  }
});

onBeforeUnmount(() => {
  if (recording.value) {
    voiceStore.cancelRecording();
  }
  if (speaking.value) {
    voiceStore.cancelSpeech();
  }
});
</script>

<template>
  <div class="voice-control" :class="{ compact }">
    <button
      class="voice-button"
      type="button"
      :class="{ recording, transcribing }"
      :disabled="disabled || transcribing || !recordingSupported"
      :aria-label="label"
      :title="recordingSupported ? label : '当前浏览器不支持录音'"
      @click="toggleRecording"
    >
      <span class="voice-waves" aria-hidden="true">
        <i></i><i></i><i></i><i></i>
      </span>
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <rect x="9" y="3" width="6" height="11" rx="3" />
        <path d="M5.5 11.5a6.5 6.5 0 0 0 13 0M12 18v3M9 21h6" />
      </svg>
      <span v-if="!compact" class="voice-label">{{ label }}</span>
    </button>
    <p v-if="error" class="voice-error" role="alert">{{ error }}</p>
  </div>
</template>

<style scoped lang="scss">
.voice-control {
  position: relative;
  display: inline-flex;
  align-items: center;
}

.voice-button {
  position: relative;
  min-width: 42px;
  min-height: 42px;
  display: inline-flex;
  gap: 8px;
  align-items: center;
  justify-content: center;
  padding: 0 12px;
  border: 1px solid var(--line-bright, rgb(179 223 217 / 24%));
  border-radius: 999px;
  background: transparent;
  color: var(--ice);
  cursor: pointer;
}

.voice-button:disabled {
  cursor: not-allowed;
  opacity: 0.4;
}

.voice-button svg {
  width: 18px;
  height: 18px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.5;
  stroke-linecap: round;
}

.voice-button.recording {
  border-color: var(--copper);
  color: var(--copper);
  box-shadow: 0 0 0 5px rgb(220 149 93 / 8%);
}

.voice-button.transcribing svg {
  opacity: 0.45;
}

.voice-waves {
  position: absolute;
  inset: 50% auto auto 50%;
  display: none;
  gap: 2px;
  align-items: center;
  height: 15px;
  transform: translate(-50%, -50%);
}

.recording .voice-waves,
.transcribing .voice-waves {
  display: flex;
}

.recording .voice-waves + svg,
.transcribing .voice-waves + svg {
  opacity: 0;
}

.voice-waves i {
  width: 2px;
  height: 5px;
  border-radius: 2px;
  background: currentColor;
  animation: voice-wave 0.8s ease-in-out infinite alternate;
}

.voice-waves i:nth-child(2) {
  animation-delay: 0.12s;
}

.voice-waves i:nth-child(3) {
  animation-delay: 0.24s;
}

.voice-waves i:nth-child(4) {
  animation-delay: 0.36s;
}

.voice-label {
  font-family: var(--font-data);
  font-size: 0.57rem;
  letter-spacing: 0.06em;
}

.voice-error {
  position: absolute;
  right: 0;
  bottom: calc(100% + 8px);
  z-index: 5;
  width: max-content;
  max-width: min(260px, 75vw);
  margin: 0;
  padding: 7px 9px;
  border: 1px solid rgb(255 136 120 / 28%);
  border-radius: 8px;
  background: #172021;
  color: var(--mobile-danger, #ff8878);
  font-size: 0.62rem;
  line-height: 1.4;
  box-shadow: 0 8px 24px rgb(0 0 0 / 28%);
}

@keyframes voice-wave {
  from {
    height: 4px;
    opacity: 0.4;
  }
  to {
    height: 14px;
    opacity: 1;
  }
}

@media (prefers-reduced-motion: reduce) {
  .voice-waves i {
    animation: none;
    height: 10px;
  }
}
</style>
