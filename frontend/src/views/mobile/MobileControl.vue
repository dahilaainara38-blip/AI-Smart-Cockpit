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
        <h1>远程控制</h1>
        <p>按用途切换，所有设备共用同一份车辆状态。</p>
      </div>
      <span class="command-state" :class="{ working: commandPending }">
        {{ commandPending ? "正在执行" : "可以操作" }}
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
        空调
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
          <span>空调</span>
          <strong>{{ state?.climate.power ? "正在运行" : "已关闭" }}</strong>
          <small>
            当前 {{ state?.climate.temperature ?? "--" }}°C，风速
            {{ state?.climate.fanLevel ?? "--" }} 档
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
          {{ state?.climate.power ? "关闭" : "开启" }}
        </button>
      </article>

      <article class="control-card temperature-card">
        <div class="card-heading">
          <h2>目标温度</h2>
          <small>{{ MIN_TEMPERATURE }} 至 {{ MAX_TEMPERATURE }}°C</small>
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
            <strong class="figure">{{ selectedTemperature }}</strong>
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
          {{
            commandPending
              ? "正在下发指令"
              : temperatureChanged
                ? `应用 ${selectedTemperature}°C`
                : "温度已同步"
          }}
        </button>
      </article>

      <article class="control-card">
        <div class="card-heading">
          <h2>座椅通风</h2>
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
            <span class="figure">{{ level - 1 }}</span>
            <small>{{ level === 1 ? "关闭" : "档" }}</small>
          </button>
        </div>
      </article>

      <article class="control-card">
        <div class="card-heading">
          <h2>风速</h2>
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
            <span class="figure">{{ level - 1 }}</span>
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
          <span>空气护理</span>
          <strong>
            {{ state?.airCare.mode ?? "AUTO" }}，湿度
            {{ state?.airCare.humidity ?? "--" }}%
          </strong>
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
          <h2>全部车窗</h2>
          <strong class="figure">{{ windowPercent }}%</strong>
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
            <h2>氛围灯</h2>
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
            {{ state?.ambientLight.power ? "关闭" : "开启" }}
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
          <span class="figure">{{ brightness }}</span>
        </div>
      </article>
    </section>

    <section v-else-if="activePanel === 'media'" class="control-stack">
      <article class="control-card">
        <div class="card-heading">
          <h2>座舱音量</h2>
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
            class="quiet-action"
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
          <h2>模拟车载音乐</h2>
          <small>{{ state?.audio.playing ? "播放中" : "已暂停" }}</small>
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
        <span>车门安全</span>
        <strong>{{ state?.doors.locked ? "车辆已锁定" : "车辆已解锁" }}</strong>
        <p>
          {{ unlockArmed
            ? "解锁需要再次点击确认，操作会在 5 秒后取消。"
            : "远程解锁属于安全操作，结果以车辆设备回传为准。" }}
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
  gap: var(--space-lg);
  padding: var(--space-sm) var(--space-md) var(--space-xl);
}

.control-heading {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: var(--space-md);
}

.control-heading h1 {
  font-family: var(--font-display);
  font-size: var(--text-display-s);
  font-weight: 400;
  line-height: 1;
}

.control-heading p {
  margin-top: var(--space-xs);
  color: var(--color-muted);
  font-size: var(--text-sm);
  line-height: 1.5;
}

.command-state {
  color: var(--color-live);
  font-size: var(--text-xs);
  white-space: nowrap;
}

.command-state.working {
  color: var(--color-accent);
}

.panel-tabs {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--space-2xs);
  padding: var(--space-2xs);
  border-radius: var(--radius-pill);
  background: var(--color-paper-2);
}

.panel-tabs button {
  min-height: var(--hit-target);
  border: 0;
  border-radius: var(--radius-pill);
  background: transparent;
  color: var(--color-muted);
  font-size: var(--text-sm);
}

.panel-tabs button:hover,
.panel-tabs button.active {
  background: var(--color-paper-3);
  color: var(--color-ink);
}

.panel-tabs button.active {
  border: 1px solid var(--color-rule-2);
}

.control-stack {
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
}

.control-card,
.security-hero {
  padding: var(--space-lg);
  border-radius: var(--radius-card);
  background: var(--color-paper-2);
}

.control-card {
  display: flex;
  flex-direction: column;
  gap: var(--space-md);
}

.card-heading,
.climate-master,
.ambient-heading,
.brightness-control,
.media-actions,
.security-facts {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-sm);
}

.card-heading h2 {
  font-family: var(--font-body);
  font-size: var(--text-lg);
  font-weight: 500;
}

.card-heading small,
.control-card > div > span,
.control-card > div > small,
.media-artist,
.security-facts span {
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.climate-master {
  background: var(--color-paper-3);
}

.climate-master > div,
.air-care-card > div {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
}

.climate-master strong,
.air-care-card strong {
  font-size: var(--text-md);
  font-weight: 500;
}

.power-switch,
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

.power-switch:hover:not(:disabled),
.quiet-action:hover:not(:disabled) {
  background: var(--color-paper-3);
}

.power-switch.active {
  border-color: var(--color-live);
  color: var(--color-live);
}

.temperature-stepper {
  display: grid;
  grid-template-columns: var(--hit-target) minmax(0, 1fr) var(--hit-target);
  gap: var(--space-sm);
  align-items: center;
}

.temperature-stepper button {
  width: var(--hit-target);
  min-height: var(--hit-target);
  border: 1px solid var(--color-rule-2);
  border-radius: 50%;
  background: transparent;
  color: var(--color-ink);
  font-size: var(--text-xl);
}

.temperature-stepper > div {
  display: flex;
  align-items: flex-start;
  justify-content: center;
}

.temperature-stepper strong {
  font-family: var(--font-display);
  font-size: clamp(4rem, 20vw, 6rem);
  font-weight: 400;
  line-height: 0.85;
}

.temperature-stepper span {
  color: var(--color-muted);
  font-family: var(--font-outlier);
  font-size: var(--text-sm);
}

.primary-action {
  min-height: var(--hit-target);
  padding-inline: var(--space-lg);
  border: 0;
  border-radius: var(--radius-pill);
  background: var(--color-accent);
  color: var(--color-accent-ink);
  font-size: var(--text-sm);
  font-weight: 500;
  white-space: nowrap;
}

.primary-action:hover:not(:disabled) {
  background: color-mix(in oklab, var(--color-accent) 84%, var(--color-ink));
}

.primary-action.danger,
.primary-action.armed {
  background: var(--color-error);
  color: var(--color-accent-ink);
}

.primary-action:disabled,
.power-switch:disabled,
.quiet-action:disabled,
.level-grid button:disabled,
.color-grid button:disabled,
.temperature-stepper button:disabled {
  border-color: var(--color-rule);
  background: var(--color-paper-2);
  color: var(--color-muted);
  cursor: not-allowed;
  opacity: 0.55;
}

.level-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--space-xs);
}

.fan-level-grid {
  grid-template-columns: repeat(6, minmax(0, 1fr));
}

.level-grid button {
  height: var(--hit-target);
  min-height: var(--hit-target);
  display: flex;
  flex-direction: column;
  gap: var(--space-2xs);
  align-items: center;
  justify-content: center;
  border: 1px solid var(--color-rule-2);
  border-radius: var(--radius-card);
  background: transparent;
  color: var(--color-muted);
}

.level-grid button:hover:not(:disabled),
.level-grid button.active {
  border-color: var(--color-accent);
  color: var(--color-accent);
}

.level-grid .figure {
  font-family: var(--font-display);
  font-size: var(--text-xl);
}

.level-grid small {
  font-size: var(--text-xs);
}

.air-care-card {
  flex-direction: row;
  align-items: center;
}

.air-care-card .primary-action {
  width: auto;
  min-width: 108px;
}

.window-preview {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--space-xs);
  min-height: 84px;
  padding: var(--space-sm);
  border-radius: var(--radius-card);
  background: var(--color-paper-3);
}

.window-preview i {
  position: relative;
  min-height: 60px;
  overflow: clip;
  border: 1px solid var(--color-rule-2);
  border-radius: var(--space-xs);
}

.window-preview i::after {
  position: absolute;
  inset: auto 0 0;
  height: var(--opening);
  background: color-mix(in oklab, var(--color-accent) 24%, transparent);
  content: "";
}

.mobile-range {
  width: 100%;
  min-height: var(--hit-target);
  accent-color: var(--color-accent);
}

.color-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: var(--space-xs);
}

.color-grid button {
  min-height: var(--hit-target);
  display: flex;
  gap: var(--space-xs);
  align-items: center;
  justify-content: center;
  border: 1px solid var(--color-rule-2);
  border-radius: var(--radius-pill);
  background: transparent;
  color: var(--color-ink-2);
  font-size: var(--text-xs);
}

.color-grid button:hover:not(:disabled),
.color-grid button.active {
  border-color: var(--color-accent);
}

.color-grid i {
  width: var(--space-sm);
  height: var(--space-sm);
  border-radius: 50%;
  background: var(--swatch);
}

.brightness-control span {
  min-width: 2.5ch;
  color: var(--color-ink-2);
  font-family: var(--font-outlier);
  font-size: var(--text-sm);
  text-align: right;
}

.media-actions {
  align-items: stretch;
}

.media-actions > * {
  flex: 1;
}

.media-track {
  color: var(--color-ink);
  font-family: var(--font-display);
  font-size: var(--text-2xl);
  font-weight: 400;
}

.security-hero {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--space-sm);
  text-align: center;
  background: var(--color-paper-3);
}

.security-symbol {
  display: grid;
  width: 64px;
  height: 64px;
  place-items: center;
  border: 1px solid var(--color-live);
  border-radius: 50%;
  color: var(--color-live);
}

.security-symbol.unlocked {
  border-color: var(--color-error);
  color: var(--color-error);
}

.security-symbol svg {
  width: 28px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.5;
  stroke-linecap: round;
}

.security-hero > span {
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.security-hero > strong {
  font-size: var(--text-lg);
  font-weight: 500;
}

.security-hero p {
  max-width: 36ch;
  color: var(--color-muted);
  font-size: var(--text-sm);
  line-height: 1.55;
}

.security-hero .primary-action {
  width: 100%;
  margin-top: var(--space-xs);
}

.security-facts {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
}

.security-facts > div {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
  min-width: 0;
}

.security-facts strong {
  font-size: var(--text-sm);
  font-weight: 500;
}
</style>
