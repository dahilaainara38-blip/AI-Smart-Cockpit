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
  return audio.artist ? `${audio.track} · ${audio.artist}` : audio.track;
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
        <span>CABIN AUDIO</span>
        <strong>{{ state?.audio.muted ? "已静音" : `音量 ${volume}%` }}</strong>
      </div>
      <button
        type="button"
        :class="{ active: state?.audio.muted }"
        :disabled="commandPending"
        @click="toggleMute"
      >
        {{ state?.audio.muted ? "UNMUTE" : "MUTE" }}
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

    <div class="audio-rule"></div>

    <div class="track-card">
      <span>{{ state?.audio.playing ? "NOW PLAYING" : "MEDIA READY" }}</span>
      <strong>{{ trackLabel }}</strong>
      <p>音乐内容为赛事要求的 Mock 数据，不接入第三方音乐账号。</p>
    </div>

    <button
      class="playback-button"
      type="button"
      :disabled="commandPending"
      @click="togglePlayback"
    >
      {{ state?.audio.playing ? "暂停播放" : "播放推荐音乐" }}
    </button>
    <button
      class="playback-button"
      type="button"
      :disabled="assistantStore.pending"
      @click="nextArtist"
    >
      {{ assistantStore.pending ? "正在切换" : "换一个歌手" }}
    </button>
  </div>
</template>

<style scoped lang="scss">
.audio-control {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 14px;
  padding-top: 28px;
}

.audio-heading,
.track-card span {
  font-family: var(--font-data);
}

.audio-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.audio-heading > div {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.audio-heading span,
.track-card span {
  color: var(--text-muted);
  font-size: 0.56rem;
  letter-spacing: 0.1em;
}

.audio-heading strong,
.track-card strong {
  font-size: 0.95rem;
  font-weight: 500;
}

.audio-heading button {
  min-width: 66px;
  min-height: 30px;
  border: 1px solid var(--line-bright);
  border-radius: 999px;
  background: transparent;
  color: var(--text-muted);
  font-family: var(--font-data);
  font-size: 0.56rem;
}

.audio-heading button.active {
  border-color: var(--copper);
  color: var(--copper);
}

.audio-range {
  width: 100%;
  accent-color: var(--ice);
}

.apply-volume,
.playback-button {
  min-height: 42px;
  border: 1px solid var(--line-bright);
  border-radius: 5px;
  background: transparent;
  color: var(--text-secondary);
  font: inherit;
  font-size: 0.72rem;
}

.apply-volume:disabled,
.playback-button:disabled,
.audio-heading button:disabled {
  cursor: not-allowed;
  opacity: 0.42;
}

.audio-rule {
  height: 1px;
  background: var(--line);
}

.track-card {
  display: flex;
  flex-direction: column;
  gap: 7px;
  padding: 15px;
  border: 1px solid var(--line);
  border-radius: 5px 18px 18px;
  background:
    linear-gradient(135deg, rgb(181 155 232 / 7%), transparent 55%),
    rgb(7 22 25 / 60%);
}

.track-card p {
  margin: 4px 0 0;
  color: var(--text-muted);
  font-size: 0.66rem;
  line-height: 1.55;
}

.playback-button {
  border-color: rgb(181 155 232 / 35%);
  color: #c7b6ea;
}
</style>
