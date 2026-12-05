<script setup lang="ts">
import { computed } from "vue";
import { storeToRefs } from "pinia";
import { useVoiceStore } from "../../stores/voice";

const props = defineProps<{
  text: string;
}>();

const voiceStore = useVoiceStore();
const { speaking } = storeToRefs(voiceStore);

const label = computed(() =>
  speaking.value ? "停止播报" : "朗读这条回复",
);

function toggleSpeech() {
  if (speaking.value) {
    voiceStore.cancelSpeech();
    return;
  }
  void voiceStore.speak(props.text);
}
</script>

<template>
  <button
    class="speak-button"
    type="button"
    :class="{ speaking }"
    :aria-label="label"
    :title="label"
    @click="toggleSpeech"
  >
    <svg viewBox="0 0 24 24" aria-hidden="true">
      <path d="M5 10v4h3l4 3V7L8 10H5Z" />
      <path v-if="speaking" d="M16 9a4 4 0 0 1 0 6M18.5 6.5a7.5 7.5 0 0 1 0 11" />
      <path v-else d="M15.5 9.5a3.5 3.5 0 0 1 0 5" />
    </svg>
    <span>{{ speaking ? "停止" : "朗读" }}</span>
  </button>
</template>

<style scoped lang="scss">
.speak-button {
  display: inline-flex;
  gap: var(--space-xs);
  align-items: center;
  min-height: var(--control-height);
  padding-inline: var(--space-sm);
  border: 1px solid var(--color-rule);
  border-radius: var(--radius-pill);
  background: transparent;
  color: var(--color-muted);
  font: inherit;
  font-size: var(--text-xs);
  white-space: nowrap;
}

.speak-button.speaking {
  border-color: var(--color-accent);
  color: var(--color-accent);
}

.speak-button:hover {
  background: var(--color-paper-3);
}

.speak-button:focus-visible {
  outline: 2px solid var(--color-focus);
  outline-offset: 2px;
}

.speak-button svg {
  width: 13px;
  height: 13px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.5;
  stroke-linecap: round;
  stroke-linejoin: round;
}
</style>
