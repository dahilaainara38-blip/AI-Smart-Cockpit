<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from "vue";
import { storeToRefs } from "pinia";
import { useVehicleStore } from "../../stores/vehicle";

const COLORS = [
  { name: "冰川青", value: "#83C7C1" },
  { name: "暖铜", value: "#DC955D" },
  { name: "钴蓝", value: "#4A90E2" },
];
const MIN_TEMPERATURE = 16;
const MAX_TEMPERATURE = 30;

const vehicleStore = useVehicleStore();
const { commandPending, state } = storeToRefs(vehicleStore);
const activePanel = ref<"climate" | "cabin" | "media" | "security">(
  "climate",
);
const selectedTemperature = ref(24);
const windowPercent = ref(0);
const brightness = ref(40);
const volume = ref(35);
const fanLevel = ref(2);
const unlockArmed = ref(false);
let unlockTimer: number | undefined;

watch(
  () => state.value?.climate.temperature,
  (value) => {
    if (typeof value === "number") {
      selectedTemperature.value = value;
    }
  },
  { immediate: true },
);

watch(
  () => state.value?.windows.positions.FRONT_LEFT,
  (value) => {
    if (typeof value === "number") {
      windowPercent.value = value;
    }
  },
  { immediate: true },
);

watch(
  () => state.value?.ambientLight.brightness,
  (value) => {
    if (typeof value === "number") {
      brightness.value = value;
    }
  },
  { immediate: true },
);

watch(
  () => state.value?.audio.volume,
  (value) => {
    if (typeof value === "number") {
      volume.value = value;
    }
  },
  { immediate: true },
);

watch(
  () => state.value?.climate.fanLevel,
  (value) => {
    if (typeof value === "number") {
      fanLevel.value = value;
    }
  },
  { immediate: true },
);

const temperatureChanged = computed(
  () =>
    !state.value ||
    selectedTemperature.value !== state.value.climate.temperature,
);

const doorLabel = computed(() => {
  if (!state.value?.doors.locked) {
    return "锁定全部车门";
  }
  return unlockArmed.value ? "再次点击确认解锁" : "车门已锁定";
});

function adjustTemperature(delta: number) {
  selectedTemperature.value = Math.min(
    MAX_TEMPERATURE,
    Math.max(MIN_TEMPERATURE, selectedTemperature.value + delta),
  );
}

async function applyTemperature() {
  await vehicleStore.sendCommand("SET_CLIMATE_TEMPERATURE", {
    temperature: selectedTemperature.value,
  });
}

async function toggleClimatePower() {
  if (!state.value) {
    return;
  }
  await vehicleStore.sendCommand("SET_CLIMATE_POWER", {
    power: !state.value.climate.power,
  });
}

async function setSeatVentilation(level: number) {
  await vehicleStore.sendCommand("SET_SEAT_VENTILATION", { level });
}

async function applyFanLevel() {
  await vehicleStore.sendCommand("SET_CLIMATE_FAN_LEVEL", {
    level: fanLevel.value,
  });
}

async function humidify() {
  await vehicleStore.sendCommand("SET_AIR_CARE_MODE", {
    mode: "HUMIDIFY",
    humidity: 55,
    ionizer: false,
  });
}

async function applyWindows() {
  await vehicleStore.sendCommand("SET_WINDOW_POSITION", {
    position: "ALL",
    percent: windowPercent.value,
  });
}

async function toggleAmbientPower() {
  if (!state.value) {
    return;
  }
  await vehicleStore.sendCommand("SET_AMBIENT_LIGHT", {
    power: !state.value.ambientLight.power,
  });
}

async function setAmbientColor(color: string) {
  await vehicleStore.sendCommand("SET_AMBIENT_LIGHT", {
    power: true,
    color,
  });
}

async function applyAmbientBrightness() {
  await vehicleStore.sendCommand("SET_AMBIENT_LIGHT", {
    brightness: brightness.value,
  });
}

async function applyVolume() {
  await vehicleStore.sendCommand("SET_VOLUME", {
    volume: volume.value,
    muted: false,
  });
}

async function toggleMute() {
  await vehicleStore.sendCommand("SET_VOLUME", {
    muted: !(state.value?.audio.muted ?? false),
  });
}

async function togglePlayback() {
  const audio = state.value?.audio;
  await vehicleStore.sendCommand("SET_MEDIA_PLAYBACK", {
    playing: !(audio?.playing ?? false),
    track: audio?.track || "城市夜航",
    artist: audio?.artist || "林间电台",
  });
}

async function toggleDoorLock() {
  if (!state.value || commandPending.value) {
    return;
  }
  if (!state.value.doors.locked) {
    await vehicleStore.sendCommand("SET_DOOR_LOCK", { locked: true });
    return;
  }
  if (!unlockArmed.value) {
    unlockArmed.value = true;
    unlockTimer = window.setTimeout(() => {
      unlockArmed.value = false;
    }, 5_000);
    return;
  }
  unlockArmed.value = false;
  if (unlockTimer) {
    window.clearTimeout(unlockTimer);
  }
  await vehicleStore.sendCommand("SET_DOOR_LOCK", { locked: false });
}

onBeforeUnmount(() => {
  if (unlockTimer) {
    window.clearTimeout(unlockTimer);
  }
});
</script>

<template>
  <div class="mobile-control">
    <header class="control-heading">
      <div>
        <span>REMOTE CONTROL</span>
        <h1>远程控制</h1>
      </div>
      <span class="command-state" :class="{ working: commandPending }">
        {{ commandPending ? "EXECUTING" : "READY" }}
      </span>
    </header>

    <div class="panel-tabs" role="tablist" aria-label="远程控制分类">
      <button
        type="button"
        role="tab"
        :aria-selected="activePanel === 'climate'"
        :class="{ active: activePanel === 'climate' }"
        @click="activePanel = 'climate'"
      >
        气候
      </button>
      <button
        type="button"
        role="tab"
        :aria-selected="activePanel === 'cabin'"
        :class="{ active: activePanel === 'cabin' }"
        @click="activePanel = 'cabin'"
      >
        座舱
      </button>
      <button
        type="button"
        role="tab"
        :aria-selected="activePanel === 'media'"
        :class="{ active: activePanel === 'media' }"
        @click="activePanel = 'media'"
      >
        音频
      </button>
      <button
        type="button"
        role="tab"
        :aria-selected="activePanel === 'security'"
        :class="{ active: activePanel === 'security' }"
        @click="activePanel = 'security'"
      >
        安全
      </button>
    </div>

    <section v-if="activePanel === 'climate'" class="control-stack">
      <article class="control-card climate-master">
        <div>
          <span>CLIMATE SYSTEM</span>
          <strong>{{ state?.climate.power ? "空调运行中" : "空调已关闭" }}</strong>
          <small>
            当前 {{ state?.climate.temperature ?? "--" }}°C · 风量
            {{ state?.climate.fanLevel ?? "--" }}
          </small>
        </div>
        <button
          class="power-switch"
          type="button"
          :class="{ active: state?.climate.power }"
          :aria-pressed="state?.climate.power ?? false"
          :disabled="commandPending"
          @click="toggleClimatePower"
        >
          {{ state?.climate.power ? "ON" : "OFF" }}
        </button>
      </article>

      <article class="control-card temperature-card">
        <div class="card-heading">
          <span>目标温度</span>
          <small>{{ MIN_TEMPERATURE }}–{{ MAX_TEMPERATURE }}°C</small>
        </div>
        <div class="temperature-stepper">
          <button
            type="button"
            aria-label="降低目标温度"
            :disabled="commandPending || selectedTemperature <= MIN_TEMPERATURE"
            @click="adjustTemperature(-1)"
          >
            −
          </button>
          <div>
            <strong>{{ selectedTemperature }}</strong>
            <span>°C</span>
          </div>
          <button
            type="button"
            aria-label="升高目标温度"
            :disabled="commandPending || selectedTemperature >= MAX_TEMPERATURE"
            @click="adjustTemperature(1)"
          >
            +
          </button>
        </div>
        <button
          class="primary-action"
          type="button"
          :disabled="commandPending || !temperatureChanged"
          @click="applyTemperature"
        >
          {{ commandPending
            ? "正在下发指令"
            : temperatureChanged
              ? `应用 ${selectedTemperature}°C`
              : "温度已同步" }}
        </button>
      </article>

      <article class="control-card">
        <div class="card-heading">
          <span>座椅通风</span>
          <small>当前 {{ state?.seat.ventilation ?? 0 }} 档</small>
        </div>
        <div class="level-grid" aria-label="座椅通风档位">
          <button
            v-for="level in 4"
            :key="level"
            type="button"
            :class="{ active: state?.seat.ventilation === level - 1 }"
            :disabled="commandPending"
            @click="setSeatVentilation(level - 1)"
          >
            <span>{{ level - 1 }}</span>
            <small>{{ level === 1 ? "关闭" : "档" }}</small>
          </button>
        </div>
      </article>

      <article class="control-card">
        <div class="card-heading">
          <span>风速</span>
          <small>当前 {{ state?.climate.fanLevel ?? 0 }} 档</small>
        </div>
        <div class="level-grid fan-level-grid">
          <button
            v-for="level in 6"
            :key="level"
            type="button"
            :class="{ active: fanLevel === level - 1 }"
            :disabled="commandPending"
            @click="fanLevel = level - 1"
          >
            <span>{{ level - 1 }}</span>
            <small>{{ level === 1 ? "关闭" : "档" }}</small>
          </button>
        </div>
        <button
          class="primary-action"
          type="button"
          :disabled="commandPending || fanLevel === state?.climate.fanLevel"
          @click="applyFanLevel"
        >
          应用风速
        </button>
      </article>

      <article class="control-card air-care-card">
        <div>
          <span>AIR CARE</span>
          <strong>{{ state?.airCare.mode ?? "AUTO" }}</strong>
          <small>湿度 {{ state?.airCare.humidity ?? "--" }}%</small>
        </div>
        <button
          class="primary-action"
          type="button"
          :disabled="commandPending"
          @click="humidify"
        >
          开启加湿
        </button>
      </article>
    </section>

    <section v-else-if="activePanel === 'cabin'" class="control-stack">
      <article class="control-card window-card">
        <div class="card-heading">
          <span>全部车窗</span>
          <strong>{{ windowPercent }}%</strong>
        </div>
        <div class="window-preview" aria-hidden="true">
          <i
            v-for="item in 4"
            :key="item"
            :style="{ '--opening': `${windowPercent}%` }"
          ></i>
        </div>
        <input
          v-model.number="windowPercent"
          class="mobile-range"
          type="range"
          min="0"
          max="100"
          step="5"
          aria-label="全部车窗开度"
        />
        <button
          class="primary-action"
          type="button"
          :disabled="commandPending"
          @click="applyWindows"
        >
          应用车窗开度
        </button>
      </article>

      <article class="control-card">
        <div class="ambient-heading">
          <div class="card-heading">
            <span>氛围灯</span>
            <small>当前亮度 {{ brightness }}%</small>
          </div>
          <button
            class="power-switch"
            type="button"
            :class="{ active: state?.ambientLight.power }"
            :aria-pressed="state?.ambientLight.power ?? false"
            :disabled="commandPending"
            @click="toggleAmbientPower"
          >
            {{ state?.ambientLight.power ? "ON" : "OFF" }}
          </button>
        </div>
        <div class="color-grid">
          <button
            v-for="color in COLORS"
            :key="color.value"
            type="button"
            :class="{
              active: state?.ambientLight.color.toUpperCase() === color.value,
            }"
            :style="{ '--swatch': color.value }"
            :disabled="commandPending"
            @click="setAmbientColor(color.value)"
          >
            <i></i>
            <span>{{ color.name }}</span>
          </button>
        </div>
        <div class="brightness-control">
          <input
            v-model.number="brightness"
            class="mobile-range"
            type="range"
            min="0"
            max="100"
            step="5"
            aria-label="氛围灯亮度"
            @change="applyAmbientBrightness"
          />
          <span>{{ brightness }}</span>
        </div>
      </article>
    </section>

    <section v-else-if="activePanel === 'media'" class="control-stack">
      <article class="control-card">
        <div class="card-heading">
          <span>座舱音量</span>
          <small>{{ state?.audio.muted ? "已静音" : `${volume}%` }}</small>
        </div>
        <input
          v-model.number="volume"
          class="mobile-range"
          type="range"
          min="0"
          max="100"
          step="5"
          aria-label="座舱音量"
        />
        <div class="media-actions">
          <button
            class="primary-action"
            type="button"
            :disabled="commandPending || volume === state?.audio.volume"
            @click="applyVolume"
          >
            应用音量
          </button>
          <button
            class="primary-action"
            type="button"
            :disabled="commandPending"
            @click="toggleMute"
          >
            {{ state?.audio.muted ? "取消静音" : "静音" }}
          </button>
        </div>
      </article>

      <article class="control-card">
        <div class="card-heading">
          <span>Mock 车载音乐</span>
          <small>{{ state?.audio.playing ? "PLAYING" : "PAUSED" }}</small>
        </div>
        <strong class="media-track">
          {{ state?.audio.track || "城市夜航" }}
        </strong>
        <small class="media-artist">
          {{ state?.audio.artist || "林间电台" }}
        </small>
        <button
          class="primary-action"
          type="button"
          :disabled="commandPending"
          @click="togglePlayback"
        >
          {{ state?.audio.playing ? "暂停播放" : "播放推荐音乐" }}
        </button>
      </article>
    </section>

    <section v-else class="control-stack">
      <article class="security-hero">
        <div class="security-symbol" :class="{ unlocked: !state?.doors.locked }">
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <rect x="5" y="10" width="14" height="10" rx="2" />
            <path
              :d="state?.doors.locked
                ? 'M8 10V7a4 4 0 0 1 8 0v3'
                : 'M8 10V7a4 4 0 0 1 7.5-2'"
            />
          </svg>
        </div>
        <span>DOOR SECURITY</span>
        <strong>{{ state?.doors.locked ? "车辆已锁定" : "车辆已解锁" }}</strong>
        <p>
          {{ unlockArmed
            ? "解锁需要再次点击确认，操作将在 5 秒后取消。"
            : "远程解锁属于安全操作，执行结果以车辆设备回传为准。" }}
        </p>
        <button
          class="primary-action"
          :class="{ danger: unlockArmed }"
          type="button"
          :disabled="commandPending"
          @click="toggleDoorLock"
        >
          {{ commandPending ? "正在执行" : doorLabel }}
        </button>
      </article>

      <article class="control-card security-facts">
        <div>
          <span>驻车状态</span>
          <strong>{{ state?.parkingState === "PARKED" ? "已驻车" : "非驻车" }}</strong>
        </div>
        <div>
          <span>车辆连接</span>
          <strong>{{ state?.online ? "在线" : "离线" }}</strong>
        </div>
        <div>
          <span>车窗</span>
          <strong>{{ windowPercent }}%</strong>
        </div>
      </article>
    </section>
  </div>
</template>

<style scoped lang="scss">
.mobile-control {
  display: flex;
  flex-direction: column;
  gap: 18px;
  padding: 10px 20px 24px;
}

.control-heading {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
}

.control-heading span,
.control-heading small,
.control-card span,
.control-card small,
.command-state,
.level-grid,
.security-hero,
.security-facts {
  font-family: var(--font-data);
}

.control-heading > div > span {
  color: var(--mobile-muted);
  font-size: 0.56rem;
  letter-spacing: 0.12em;
}

.control-heading h1 {
  margin: 7px 0 0;
  font-family: var(--font-display);
  font-size: clamp(2.45rem, 12vw, 4rem);
  font-weight: 400;
  letter-spacing: -0.065em;
  line-height: 0.95;
}

.command-state {
  margin-bottom: 5px;
  color: var(--mobile-mint);
  font-size: 0.51rem;
  letter-spacing: 0.1em;
}

.command-state.working {
  color: var(--mobile-copper);
}

.panel-tabs {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  padding: 4px;
  border: 1px solid var(--mobile-line);
  border-radius: 15px;
  background: var(--mobile-surface);
}

.panel-tabs button {
  min-height: 42px;
  border: 0;
  border-radius: 11px;
  background: transparent;
  color: var(--mobile-muted);
  font: inherit;
  font-size: 0.76rem;
}

.panel-tabs button.active {
  background: var(--mobile-raised);
  color: var(--mobile-ink);
  box-shadow: inset 0 0 0 1px var(--mobile-line);
}

.media-actions {
  display: grid;
  grid-template-columns: 1.4fr 1fr;
  gap: 8px;
}

.media-track {
  display: block;
  margin-top: 4px;
  font-family: var(--font-display);
  font-size: 1.6rem;
  font-weight: 400;
  letter-spacing: -0.035em;
}

.media-artist {
  display: block;
  margin: -9px 0 4px;
  color: var(--mobile-muted);
  font-size: 0.62rem;
}

.control-stack {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.control-card {
  display: flex;
  flex-direction: column;
  gap: 18px;
  padding: 20px;
  border: 1px solid var(--mobile-line);
  border-radius: 23px;
  background: var(--mobile-surface);
}

.control-card.climate-master {
  flex-direction: row;
  align-items: center;
  justify-content: space-between;
  background:
    radial-gradient(circle at 90% 50%, rgb(231 160 106 / 11%), transparent 40%),
    var(--mobile-surface);
}

.climate-master > div {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.climate-master span,
.card-heading small,
.security-facts span {
  color: var(--mobile-muted);
  font-size: 0.51rem;
  letter-spacing: 0.07em;
}

.climate-master strong {
  font-size: 0.95rem;
  font-weight: 500;
}

.climate-master small {
  color: var(--mobile-muted);
  font-size: 0.58rem;
}

.power-switch {
  min-width: 54px;
  min-height: 34px;
  border: 1px solid var(--mobile-line);
  border-radius: 999px;
  background: transparent;
  color: var(--mobile-muted);
  font: inherit;
  font-size: 0.61rem;
}

.power-switch.active {
  border-color: rgb(142 224 193 / 32%);
  color: var(--mobile-mint);
  background: rgb(142 224 193 / 8%);
}

.card-heading {
  display: flex;
  justify-content: space-between;
  align-items: center;
  color: var(--mobile-ink);
  font-family: var(--font-body);
  font-size: 0.86rem;
}

.card-heading strong {
  color: var(--mobile-copper);
  font-family: var(--font-display);
  font-size: 1.35rem;
  font-weight: 500;
}

.temperature-stepper {
  display: grid;
  grid-template-columns: 58px 1fr 58px;
  align-items: center;
}

.temperature-stepper button {
  width: 52px;
  height: 52px;
  border: 1px solid var(--mobile-line);
  border-radius: 50%;
  background: transparent;
  color: var(--mobile-ink);
  font-size: 1.5rem;
  font-weight: 300;
}

.temperature-stepper button:disabled {
  opacity: 0.35;
}

.temperature-stepper > div {
  display: flex;
  align-items: flex-start;
  justify-content: center;
}

.temperature-stepper strong {
  font-family: var(--font-display);
  font-size: 5.7rem;
  font-weight: 300;
  letter-spacing: -0.09em;
  line-height: 0.85;
}

.temperature-stepper span {
  margin: 8px 0 0 5px;
  color: var(--mobile-copper);
  font-family: var(--font-data);
  font-size: 0.65rem;
}

.primary-action {
  min-height: 48px;
  border: 1px solid rgb(142 224 193 / 28%);
  border-radius: 14px;
  background: rgb(142 224 193 / 8%);
  color: var(--mobile-mint);
  font: inherit;
  font-size: 0.78rem;
  font-weight: 500;
}

.primary-action:disabled {
  border-color: var(--mobile-line);
  background: rgb(255 255 255 / 2%);
  color: var(--mobile-muted);
}

.primary-action.danger {
  border-color: rgb(255 136 120 / 42%);
  color: var(--mobile-danger);
  background: rgb(255 136 120 / 9%);
}

.level-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 8px;
}

.fan-level-grid {
  grid-template-columns: repeat(6, 1fr);
}

.fan-level-grid button {
  min-height: 52px;
}

.air-care-card {
  flex-direction: row;
  align-items: center;
  justify-content: space-between;
}

.air-care-card > div {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.air-care-card span,
.air-care-card small {
  color: var(--mobile-muted);
  font-size: 0.54rem;
}

.air-care-card .primary-action {
  width: auto;
  min-width: 96px;
}

.level-grid button {
  min-height: 62px;
  display: flex;
  flex-direction: column;
  gap: 4px;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--mobile-line);
  border-radius: 14px;
  background: transparent;
  color: var(--mobile-muted);
}

.level-grid button.active {
  border-color: rgb(231 160 106 / 35%);
  color: var(--mobile-copper);
  background: rgb(231 160 106 / 6%);
}

.level-grid span {
  font-family: var(--font-display);
  font-size: 1.45rem;
}

.level-grid small {
  font-size: 0.48rem;
}

.window-preview {
  height: 84px;
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 7px;
  padding: 8px;
  border: 1px solid var(--mobile-line);
  border-radius: 15px;
}

.window-preview i {
  position: relative;
  overflow: hidden;
  border: 1px solid rgb(173 220 211 / 20%);
  border-radius: 7px 7px 3px 3px;
}

.window-preview i::after {
  position: absolute;
  inset: 0 0 auto;
  height: calc(var(--opening) * 0.7);
  background: linear-gradient(180deg, rgb(142 224 193 / 15%), transparent);
  content: "";
}

.mobile-range {
  width: 100%;
  accent-color: var(--mobile-mint);
}

.ambient-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.color-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
}

.color-grid button {
  min-height: 67px;
  display: flex;
  flex-direction: column;
  gap: 7px;
  align-items: center;
  justify-content: center;
  border: 1px solid var(--mobile-line);
  border-radius: 15px;
  background: transparent;
  color: var(--mobile-muted);
  font: inherit;
  font-size: 0.61rem;
}

.color-grid button.active {
  border-color: color-mix(in srgb, var(--swatch) 55%, transparent);
  color: var(--mobile-ink);
}

.color-grid i {
  width: 20px;
  height: 20px;
  border-radius: 50%;
  background: var(--swatch);
  box-shadow: 0 0 16px color-mix(in srgb, var(--swatch) 32%, transparent);
}

.brightness-control {
  display: grid;
  grid-template-columns: 1fr auto;
  gap: 12px;
  align-items: center;
}

.brightness-control span {
  color: var(--mobile-copper);
  font-family: var(--font-data);
  font-size: 0.7rem;
}

.security-hero {
  display: flex;
  flex-direction: column;
  gap: 10px;
  align-items: center;
  padding: 30px 22px 22px;
  border: 1px solid var(--mobile-line);
  border-radius: 28px;
  background:
    radial-gradient(circle at 50% 24%, rgb(142 224 193 / 12%), transparent 38%),
    var(--mobile-surface);
  text-align: center;
}

.security-symbol {
  width: 76px;
  height: 76px;
  display: grid;
  place-items: center;
  margin-bottom: 4px;
  border: 1px solid rgb(142 224 193 / 28%);
  border-radius: 50%;
  color: var(--mobile-mint);
  background: rgb(142 224 193 / 6%);
}

.security-symbol.unlocked {
  border-color: rgb(255 136 120 / 30%);
  color: var(--mobile-danger);
  background: rgb(255 136 120 / 6%);
}

.security-symbol svg {
  width: 32px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.4;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.security-hero > span {
  color: var(--mobile-muted);
  font-size: 0.52rem;
  letter-spacing: 0.1em;
}

.security-hero > strong {
  font-family: var(--font-display);
  font-size: 2.2rem;
  font-weight: 400;
  letter-spacing: -0.04em;
}

.security-hero p {
  max-width: 30ch;
  margin: 0 0 8px;
  color: var(--mobile-muted);
  font-family: var(--font-body);
  font-size: 0.72rem;
  line-height: 1.65;
}

.security-hero .primary-action {
  width: 100%;
}

.security-facts {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px;
}

.security-facts > div {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.security-facts strong {
  font-family: var(--font-body);
  font-size: 0.8rem;
  font-weight: 500;
}
</style>
