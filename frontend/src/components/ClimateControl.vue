<script setup lang="ts">
import { computed, ref, watch } from "vue";
import { storeToRefs } from "pinia";
import { useVehicleStore } from "../stores/vehicle";
import AudioControl from "./AudioControl.vue";
import CabinControls from "./CabinControls.vue";

const MIN_TEMPERATURE = 16;
const MAX_TEMPERATURE = 30;

const store = useVehicleStore();
const { state, commandPending, error } = storeToRefs(store);
const selectedTemperature = ref(24);
const selectedFanLevel = ref(2);
const activePanel = ref<"climate" | "cabin" | "audio">("climate");

watch(
  () => state.value?.climate.temperature,
  (temperature) => {
    if (typeof temperature === "number") {
      selectedTemperature.value = temperature;
    }
  },
  { immediate: true },
);

watch(
  () => state.value?.climate.fanLevel,
  (level) => {
    if (typeof level === "number") {
      selectedFanLevel.value = level;
    }
  },
  { immediate: true },
);

const ticks = computed(() =>
  Array.from({ length: MAX_TEMPERATURE - MIN_TEMPERATURE + 1 }, (_, index) => {
    const value = MIN_TEMPERATURE + index;
    return {
      value,
      angle: -130 + index * (260 / (MAX_TEMPERATURE - MIN_TEMPERATURE)),
      active: value <= selectedTemperature.value,
    };
  }),
);

const dialAngle = computed(
  () =>
    -130 +
    ((selectedTemperature.value - MIN_TEMPERATURE) /
      (MAX_TEMPERATURE - MIN_TEMPERATURE)) *
      260,
);

const hasPendingChange = computed(
  () =>
    !state.value ||
    selectedTemperature.value !== state.value.climate.temperature,
);

function adjust(delta: number) {
  selectedTemperature.value = Math.min(
    MAX_TEMPERATURE,
    Math.max(MIN_TEMPERATURE, selectedTemperature.value + delta),
  );
}

async function applyTemperature() {
  await store.applyTemperature(selectedTemperature.value);
}

async function applyFanLevel() {
  await store.sendCommand("SET_CLIMATE_FAN_LEVEL", {
    level: selectedFanLevel.value,
  });
}

async function humidify() {
  await store.sendCommand("SET_AIR_CARE_MODE", {
    mode: "HUMIDIFY",
    humidity: 55,
    ionizer: false,
  });
}
</script>

<template>
  <section class="climate-panel" aria-label="空调控制">
    <div class="panel-heading">
      <div class="panel-switch" role="tablist" aria-label="设备控制面板">
        <button
          type="button"
          role="tab"
          :aria-selected="activePanel === 'climate'"
          :class="{ active: activePanel === 'climate' }"
          @click="activePanel = 'climate'"
        >
          CLIMATE
        </button>
        <button
          type="button"
          role="tab"
          :aria-selected="activePanel === 'cabin'"
          :class="{ active: activePanel === 'cabin' }"
          @click="activePanel = 'cabin'"
        >
          CABIN
        </button>
        <button
          type="button"
          role="tab"
          :aria-selected="activePanel === 'audio'"
          :class="{ active: activePanel === 'audio' }"
          @click="activePanel = 'audio'"
        >
          AUDIO
        </button>
      </div>
      <span :class="{ active: state?.climate.power }">
        {{ activePanel === "climate"
          ? state?.climate.power ? "ACTIVE" : "STANDBY"
          : activePanel === "audio"
            ? state?.audio.playing ? "PLAYING" : "MEDIA READY"
            : "DEVICE BUS" }}
      </span>
    </div>

    <div v-if="activePanel === 'climate'" class="climate-view">
    <div class="climate-title">
      <p>座舱温度</p>
      <span>{{ state?.climate.mode ?? "AUTO" }} / FAN {{ state?.climate.fanLevel ?? "--" }}</span>
    </div>

    <div class="dial-wrap">
      <div class="temperature-ticks" aria-hidden="true">
        <i
          v-for="tick in ticks"
          :key="tick.value"
          :class="{ active: tick.active }"
          :style="{ transform: `rotate(${tick.angle}deg)` }"
        ></i>
      </div>

      <div class="dial">
        <div
          class="dial-arc"
          :style="{ '--temperature-angle': `${dialAngle}deg` }"
        ></div>
        <div class="dial-content">
          <span class="dial-label">SET TEMPERATURE</span>
          <strong>{{ selectedTemperature }}</strong>
          <span class="degree">°C</span>
        </div>
      </div>
    </div>

    <div class="temperature-actions">
      <button
        type="button"
        aria-label="降低温度"
        :disabled="commandPending || selectedTemperature <= MIN_TEMPERATURE"
        @click="adjust(-1)"
      >
        −
      </button>
      <button
        type="button"
        aria-label="升高温度"
        :disabled="commandPending || selectedTemperature >= MAX_TEMPERATURE"
        @click="adjust(1)"
      >
        +
      </button>
    </div>

    <div class="climate-aux">
      <div>
        <span>FAN LEVEL</span>
        <div class="fan-levels">
          <button
            v-for="level in 6"
            :key="level"
            type="button"
            :class="{ active: selectedFanLevel === level - 1 }"
            :disabled="commandPending"
            @click="selectedFanLevel = level - 1"
          >
            {{ level - 1 }}
          </button>
        </div>
      </div>
      <button
        class="fan-apply"
        type="button"
        :disabled="commandPending || selectedFanLevel === state?.climate.fanLevel"
        @click="applyFanLevel"
      >
        应用风速
      </button>
    </div>
    <div class="air-care">
      <div>
        <span>AIR CARE</span>
        <strong>
          {{ state?.airCare.mode ?? "AUTO" }} /
          {{ state?.airCare.humidity ?? "--" }}%
        </strong>
      </div>
      <button type="button" :disabled="commandPending" @click="humidify">
        开启加湿
      </button>
    </div>

    <button
      class="apply-button"
      type="button"
      :disabled="commandPending || !hasPendingChange"
      @click="applyTemperature"
    >
      <span>
        {{ commandPending ? "正在执行设备指令" : hasPendingChange ? `应用 ${selectedTemperature}°C` : "温度已同步" }}
      </span>
      <span class="button-arrow">↗</span>
    </button>
    </div>

    <CabinControls v-else-if="activePanel === 'cabin'" />
    <AudioControl v-else />

    <p v-if="error" class="command-error" role="alert">{{ error }}</p>
    <p v-else class="command-hint">
      {{ activePanel === "climate"
        ? "温度变化由虚拟汽车执行后才会显示"
        : activePanel === "cabin"
          ? "所有设备状态均以虚拟汽车执行结果为准"
          : "音量和播放状态由虚拟汽车统一执行与同步" }}
    </p>
  </section>
</template>

<style scoped lang="scss">
.climate-panel {
  min-height: 0;
  display: flex;
  flex-direction: column;
  padding: clamp(18px, 2.2vw, 32px);
  border: 1px solid var(--line);
  border-radius: 8px 28px 28px 8px;
  background:
    radial-gradient(circle at 50% 48%, rgb(217 143 86 / 8%), transparent 42%),
    var(--panel);
  overflow: hidden;
}

.panel-heading {
  display: flex;
  justify-content: space-between;
  color: var(--text-muted);
  font-family: var(--font-data);
  font-size: 0.67rem;
  letter-spacing: 0.13em;
}

.panel-heading .active {
  color: var(--copper);
}

.panel-switch {
  display: flex;
  gap: 4px;
}

.panel-switch button {
  padding: 4px 7px;
  border: 0;
  border-bottom: 1px solid transparent;
  background: transparent;
  color: var(--text-muted);
  font-family: var(--font-data);
  font-size: 0.6rem;
  letter-spacing: 0.1em;
  cursor: pointer;
}

.panel-switch button.active {
  border-bottom-color: var(--copper);
  color: var(--text-primary);
}

.climate-view {
  min-height: 0;
  display: flex;
  flex: 1;
  flex-direction: column;
}

.climate-aux,
.air-care {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  margin-bottom: 10px;
}

.climate-aux > div,
.air-care > div {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.climate-aux span,
.air-care span {
  color: var(--text-muted);
  font-family: var(--font-data);
  font-size: 0.54rem;
  letter-spacing: 0.09em;
}

.fan-levels {
  display: flex;
  gap: 3px;
}

.fan-levels button {
  width: 25px;
  height: 25px;
  border: 1px solid var(--line);
  border-radius: 50%;
  background: transparent;
  color: var(--text-muted);
  font-family: var(--font-data);
  font-size: 0.56rem;
}

.fan-levels button.active {
  border-color: var(--copper);
  color: var(--copper);
}

.fan-apply,
.air-care button {
  min-height: 32px;
  padding: 0 10px;
  border: 1px solid var(--line-bright);
  border-radius: 4px;
  background: transparent;
  color: var(--text-secondary);
  font-size: 0.62rem;
}

.air-care strong {
  font-family: var(--font-data);
  font-size: 0.68rem;
  font-weight: 500;
}

.climate-title {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: 12px;
  margin-top: clamp(22px, 4vh, 44px);
}

.climate-title p {
  margin: 0;
  font-size: clamp(1.1rem, 1.6vw, 1.45rem);
  font-weight: 500;
}

.climate-title span {
  color: var(--text-muted);
  font-family: var(--font-data);
  font-size: 0.6rem;
  letter-spacing: 0.09em;
}

.dial-wrap {
  position: relative;
  align-self: center;
  display: grid;
  place-items: center;
  width: min(100%, 310px);
  aspect-ratio: 1;
  margin: auto 0;
}

.dial {
  position: relative;
  display: grid;
  place-items: center;
  width: 72%;
  aspect-ratio: 1;
  border: 1px solid rgb(218 151 100 / 22%);
  border-radius: 50%;
  background:
    radial-gradient(circle at 50% 35%, rgb(255 255 255 / 5%), transparent 45%),
    rgb(7 22 25 / 78%);
  box-shadow:
    inset 0 0 35px rgb(224 150 94 / 5%),
    0 18px 60px rgb(0 0 0 / 24%);
}

.dial-arc {
  position: absolute;
  inset: -3px;
  border-radius: 50%;
  background: conic-gradient(
    from 220deg,
    var(--copper) 0deg,
    var(--copper) var(--temperature-angle),
    transparent var(--temperature-angle),
    transparent 260deg
  );
  mask: radial-gradient(farthest-side, transparent calc(100% - 4px), #000 0);
}

.dial-content {
  display: flex;
  flex-direction: column;
  align-items: center;
  transform: translateY(3px);
}

.dial-label {
  color: var(--text-muted);
  font-family: var(--font-data);
  font-size: 0.55rem;
  letter-spacing: 0.12em;
}

.dial-content strong {
  margin-top: 5px;
  font-family: var(--font-display);
  font-size: clamp(4rem, 6.2vw, 7rem);
  font-weight: 300;
  letter-spacing: -0.1em;
  line-height: 0.95;
}

.degree {
  color: var(--copper);
  font-family: var(--font-data);
  font-size: 0.75rem;
  letter-spacing: 0.12em;
}

.temperature-ticks {
  position: absolute;
  inset: 0;
}

.temperature-ticks i {
  position: absolute;
  inset: 0;
  border-radius: 50%;
}

.temperature-ticks i::after {
  position: absolute;
  top: 1px;
  left: 50%;
  width: 1px;
  height: 8px;
  background: rgb(222 235 230 / 16%);
  content: "";
}

.temperature-ticks i.active::after {
  height: 12px;
  background: var(--copper);
}

.temperature-actions {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
  margin-bottom: 12px;
}

.temperature-actions button {
  min-height: 46px;
  border: 1px solid var(--line-bright);
  border-radius: 999px;
  background: transparent;
  color: var(--text-primary);
  font-size: 1.45rem;
  cursor: pointer;
  transition:
    border-color 160ms ease,
    background 160ms ease;
}

.temperature-actions button:hover:not(:disabled) {
  border-color: var(--copper);
  background: rgb(222 148 92 / 8%);
}

.temperature-actions button:disabled,
.apply-button:disabled {
  cursor: not-allowed;
  opacity: 0.44;
}

.apply-button {
  display: flex;
  align-items: center;
  justify-content: space-between;
  min-height: 52px;
  padding: 0 18px;
  border: 0;
  border-radius: 6px;
  background: var(--copper);
  color: #102024;
  font-weight: 650;
  cursor: pointer;
  transition:
    transform 160ms ease,
    background 160ms ease;
}

.apply-button:hover:not(:disabled) {
  background: #efa86f;
  transform: translateY(-1px);
}

.button-arrow {
  font-size: 1.15rem;
}

.command-hint,
.command-error {
  min-height: 18px;
  margin: 10px 0 0;
  color: var(--text-muted);
  font-size: 0.68rem;
}

.command-error {
  color: #f0ae83;
}

@media (max-width: 900px) {
  .climate-panel {
    border-radius: 24px;
  }

  .dial-wrap {
    max-width: 290px;
  }
}
</style>
