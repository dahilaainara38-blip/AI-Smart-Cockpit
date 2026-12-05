<script setup lang="ts">
import { computed, ref, watch } from "vue";
import { storeToRefs } from "pinia";
import { useAssistantStore } from "../stores/assistant";
import { useVehicleStore } from "../stores/vehicle";

const store = useVehicleStore();
const assistantStore = useAssistantStore();
const { state, commandPending } = storeToRefs(store);
const volume = ref(35);

watch(
  () => state.value?.audio.volume,
  (value) => {
    if (typeof value === "number") {
      volume.value = value;
    }
  },
  { immediate: true },
);

const trackLabel = computed(() => {
  const audio = state.value?.audio;
  if (!audio?.track) {
    return "尚未选择曲目";
  }
  return audio.artist ? `${audio.track}，${audio.artist}` : audio.track;
});

async function applyVolume() {
  await store.sendCommand("SET_VOLUME", {
    volume: volume.value,
    muted: false,
  });
}

async function toggleMute() {
  await store.sendCommand("SET_VOLUME", {
    muted: !(state.value?.audio.muted ?? false),
  });
}

async function togglePlayback() {
  const audio = state.value?.audio;
  await store.sendCommand("SET_MEDIA_PLAYBACK", {
    playing: !(audio?.playing ?? false),
    track: audio?.track || "城市夜航",
    artist: audio?.artist || "林间电台",
  });
}

async function nextArtist() {
  const response = await assistantStore.send("换一个歌手");
  if (response?.command) {
    store.acceptCommand(response.command);
  }
}
</script>

<template>
  <div class="audio-control">
    <div class="audio-heading">
      <div>
        <h3>座舱音频</h3>
        <strong>{{ state?.audio.muted ? "已静音" : `音量 ${volume}%` }}</strong>
      </div>
      <button
        type="button"
        :class="{ active: state?.audio.muted }"
        :disabled="commandPending"
        @click="toggleMute"
      >
        {{ state?.audio.muted ? "取消静音" : "静音" }}
      </button>
    </div>

    <input
      v-model.number="volume"
      class="audio-range"
      type="range"
      min="0"
      max="100"
      step="5"
      aria-label="座舱音量"
    />

    <button
      class="apply-volume"
      type="button"
      :disabled="commandPending || volume === state?.audio.volume"
      @click="applyVolume"
    >
      应用音量
    </button>

    <div class="track-card">
      <span>{{ state?.audio.playing ? "正在播放" : "媒体就绪" }}</span>
      <strong>{{ trackLabel }}</strong>
      <p>音乐内容使用比赛要求的模拟数据。</p>
    </div>

    <div class="playback-actions">
      <button
        class="quiet-action"
        type="button"
        :disabled="commandPending"
        @click="togglePlayback"
      >
        {{ state?.audio.playing ? "暂停播放" : "播放推荐音乐" }}
      </button>
      <button
        class="quiet-action"
        type="button"
        :disabled="assistantStore.pending"
        @click="nextArtist"
      >
        {{ assistantStore.pending ? "正在切换" : "换一个歌手" }}
      </button>
    </div>
  </div>
</template>

<style scoped lang="scss">
.audio-control {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: var(--space-md);
  padding-top: var(--space-lg);
}

.audio-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-sm);
}

.audio-heading > div {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
}

.audio-heading h3 {
  font-family: var(--font-body);
  font-size: var(--text-lg);
  font-weight: 500;
}

.audio-heading strong {
  color: var(--color-muted);
  font-size: var(--text-sm);
  font-weight: 400;
}

.audio-heading button,
.quiet-action {
  min-height: var(--hit-target);
  padding-inline: var(--space-md);
  border: 1px solid var(--color-rule-2);
  border-radius: var(--radius-pill);
  background: transparent;
  color: var(--color-ink);
  font-size: var(--text-sm);
  white-space: nowrap;
}

.audio-heading button:hover:not(:disabled),
.quiet-action:hover:not(:disabled) {
  background: var(--color-paper-3);
}

.audio-heading button.active {
  border-color: var(--color-accent);
  color: var(--color-accent);
}

.audio-range {
  width: 100%;
  min-height: var(--hit-target);
  accent-color: var(--color-accent);
}

.apply-volume {
  min-height: var(--hit-target);
  border: 0;
  border-radius: var(--radius-pill);
  background: var(--color-accent);
  color: var(--color-accent-ink);
  font-weight: 500;
}

.apply-volume:hover:not(:disabled) {
  background: color-mix(in oklab, var(--color-accent) 84%, var(--color-ink));
}

.apply-volume:disabled,
.audio-heading button:disabled,
.quiet-action:disabled {
  border-color: var(--color-rule);
  background: var(--color-paper-2);
  color: var(--color-muted);
  cursor: not-allowed;
  opacity: 0.55;
}

.track-card {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
  margin-top: var(--space-sm);
  padding: var(--space-lg);
  border-radius: var(--radius-card);
  background: var(--color-paper-3);
}

.track-card span {
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.track-card strong {
  color: var(--color-ink);
  font-family: var(--font-display);
  font-size: var(--text-2xl);
  font-weight: 400;
}

.track-card p {
  margin-top: var(--space-xs);
  color: var(--color-muted);
  font-size: var(--text-sm);
  line-height: 1.55;
}

.playback-actions {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-xs);
  margin-top: auto;
}
</style>
