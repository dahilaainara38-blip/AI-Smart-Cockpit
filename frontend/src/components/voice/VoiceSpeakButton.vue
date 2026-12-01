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
  gap: 5px;
  align-items: center;
  padding: 3px 7px;
  border: 1px solid var(--line, rgb(179 223 217 / 11%));
  border-radius: 999px;
  background: transparent;
  color: var(--mobile-muted, var(--text-muted));
  font: inherit;
  font-family: var(--font-data);
  font-size: 0.5rem;
  cursor: pointer;
}

.speak-button.speaking {
  border-color: var(--copper);
  color: var(--copper);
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
