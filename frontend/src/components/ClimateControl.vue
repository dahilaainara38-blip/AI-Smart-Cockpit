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
  <section class="climate-panel" aria-label="设备控制">
    <div class="panel-heading">
      <div class="panel-switch" role="tablist" aria-label="设备控制面板">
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
          :aria-selected="activePanel === 'audio'"
          :class="{ active: activePanel === 'audio' }"
          @click="activePanel = 'audio'"
        >
          音频
        </button>
      </div>
      <span :class="{ active: state?.climate.power }">
        {{ activePanel === "climate"
          ? state?.climate.power ? "运行中" : "待机"
          : activePanel === "audio"
            ? state?.audio.playing ? "播放中" : "媒体就绪"
            : state?.doors.locked ? "车门已锁定" : "车门已解锁" }}
      </span>
    </div>

    <div v-if="activePanel === 'climate'" class="climate-view">
      <div class="climate-title">
        <h3>座舱温度</h3>
        <span>
          {{ state?.climate.mode ?? "AUTO" }}，风速
          {{ state?.climate.fanLevel ?? "--" }} 档
        </span>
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
            <span class="dial-label">目标温度</span>
            <strong>{{ selectedTemperature }}</strong>
            <span class="degree">°C</span>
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
      </div>

      <button
        class="apply-button"
        type="button"
        :disabled="commandPending || !hasPendingChange"
        @click="applyTemperature"
      >
        {{
          commandPending
            ? "正在执行设备指令"
            : hasPendingChange
              ? `应用 ${selectedTemperature}°C`
              : "温度已同步"
        }}
      </button>

      <div class="climate-aux">
        <div>
          <span>风速</span>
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
          class="quiet-action"
          type="button"
          :disabled="commandPending || selectedFanLevel === state?.climate.fanLevel"
          @click="applyFanLevel"
        >
          应用风速
        </button>
      </div>

      <div class="air-care">
        <div>
          <span>空气护理</span>
          <strong>
            {{ state?.airCare.mode ?? "AUTO" }}，湿度
            {{ state?.airCare.humidity ?? "--" }}%
          </strong>
        </div>
        <button
          class="quiet-action"
          type="button"
          :disabled="commandPending"
          @click="humidify"
        >
          开启加湿
        </button>
      </div>

    </div>

    <CabinControls v-else-if="activePanel === 'cabin'" />
    <AudioControl v-else />

    <p v-if="error" class="command-error" role="alert">{{ error }}</p>
    <p v-else class="command-hint">
      {{ activePanel === "climate"
        ? "指令会先由虚拟汽车执行，再同步到所有页面。"
        : activePanel === "cabin"
          ? "车窗、氛围灯和门锁共用同一份车辆状态。"
          : "音量和播放状态会同步到座舱端与手机端。" }}
    </p>
  </section>
</template>

<style scoped lang="scss">
/* Hallmark · answered F4 · the composer and climate controls sit in separate task panels */
.climate-panel {
  min-height: 0;
  display: grid;
  grid-template-rows: auto minmax(0, 1fr) auto;
  gap: var(--space-xs);
  padding: var(--space-lg);
  border-radius: var(--radius-card);
  background: var(--color-paper-2);
  overflow: clip;
}

.panel-heading {
  display: flex;
  justify-content: space-between;
  gap: var(--space-sm);
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.panel-heading > span {
  white-space: nowrap;
}

.panel-heading .active {
  color: var(--color-accent);
}

.panel-switch {
  display: flex;
  gap: var(--space-2xs);
}

.panel-switch button {
  min-height: var(--control-height);
  padding-inline: var(--space-sm);
  border: 0;
  border-radius: var(--radius-pill);
  background: transparent;
  color: var(--color-muted);
  font-size: var(--text-xs);
  white-space: nowrap;
}

.panel-switch button:hover {
  color: var(--color-ink);
  background: var(--color-paper-3);
}

.panel-switch button.active {
  color: var(--color-ink);
  background: var(--color-paper-3);
}

.climate-view {
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow-y: auto;
  padding-inline-end: var(--space-xs);
  scrollbar-width: thin;
  scrollbar-color: var(--color-rule-2) transparent;
}

.climate-panel > .cabin-controls,
.climate-panel > .audio-control {
  min-height: 0;
  overflow-y: auto;
  padding-inline-end: var(--space-xs);
  scrollbar-width: thin;
  scrollbar-color: var(--color-rule-2) transparent;
}

.climate-title {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: var(--space-sm);
  margin-top: var(--space-xs);
}

.climate-title h3 {
  font-family: var(--font-body);
  font-size: var(--text-lg);
  font-weight: 500;
}

.climate-title span {
  color: var(--color-muted);
  font-size: var(--text-xs);
  text-align: right;
}

.dial-wrap {
  position: relative;
  align-self: center;
  display: grid;
  place-items: center;
  width: min(100%, 260px);
  aspect-ratio: 1;
  margin: var(--space-xs) 0;
}

.dial {
  position: relative;
  display: grid;
  place-items: center;
  width: 74%;
  aspect-ratio: 1;
  border-radius: 50%;
  background: var(--color-paper-3);
}

.dial-arc {
  position: absolute;
  inset: -3px;
  z-index: 0;
  border-radius: 50%;
  background: conic-gradient(
    from 220deg,
    var(--color-accent) 0deg,
    var(--color-accent) var(--temperature-angle),
    transparent var(--temperature-angle),
    transparent 260deg
  );
  mask: radial-gradient(farthest-side, transparent calc(100% - 4px), var(--color-ink) 0);
}

.dial-content {
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
}

.dial-label {
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.dial-content strong {
  margin-top: var(--space-2xs);
  font-family: var(--font-display);
  font-size: clamp(4rem, 6vw, 6.25rem);
  font-weight: 400;
  font-variant-numeric: tabular-nums;
  letter-spacing: -0.04em;
  line-height: 0.95;
}

.degree {
  color: var(--color-accent);
  font-family: var(--font-outlier);
  font-size: var(--text-xs);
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
  height: var(--space-xs);
  background: var(--color-rule-2);
  content: "";
}

.temperature-ticks i.active::after {
  height: var(--space-sm);
  background: var(--color-accent);
}

.temperature-actions {
  position: absolute;
  inset: 50% 0 auto;
  display: flex;
  justify-content: space-between;
  transform: translateY(-50%);
}

.temperature-actions button {
  width: var(--hit-target);
  height: var(--hit-target);
  min-height: var(--hit-target);
  border-radius: 50%;
  border: 1px solid var(--color-rule-2);
  background: transparent;
  color: var(--color-ink);
  font-size: var(--text-xl);
  line-height: 1;
}

.temperature-actions button:hover:not(:disabled) {
  background: var(--color-paper-3);
  border-color: var(--color-accent);
}

.temperature-actions button:disabled,
.apply-button:disabled,
.quiet-action:disabled {
  border-color: var(--color-rule);
  background: var(--color-paper-2);
  color: var(--color-muted);
  cursor: not-allowed;
  opacity: 0.55;
}

.climate-aux,
.air-care {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: var(--space-sm);
  padding-top: var(--space-sm);
  border-top: 1px solid var(--color-rule);
}

.climate-aux > div,
.air-care > div {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
}

.climate-aux span,
.air-care span {
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.fan-levels {
  display: flex;
  gap: var(--space-2xs);
}

.fan-levels button {
  position: relative;
  min-width: 36px;
  min-height: 36px;
  line-height: 1;
  border: 1px solid var(--color-rule-2);
  border-radius: 50%;
  background: transparent;
  color: var(--color-muted);
  font-family: var(--font-outlier);
  font-size: var(--text-xs);
}

.fan-levels button::before {
  position: absolute;
  inset: -4px;
  content: "";
}

.fan-levels button:hover:not(:disabled),
.fan-levels button.active {
  border-color: var(--color-accent);
  color: var(--color-accent);
}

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

.quiet-action:hover:not(:disabled) {
  background: var(--color-paper-3);
}

.air-care {
  margin-top: var(--space-sm);
}

.air-care strong {
  color: var(--color-ink-2);
  font-size: var(--text-sm);
  font-weight: 500;
}

.apply-button {
  min-height: var(--hit-target);
  margin-top: var(--space-sm);
  padding-inline: var(--space-lg);
  border: 0;
  border-radius: var(--radius-pill);
  background: var(--color-accent);
  color: var(--color-accent-ink);
  font-weight: 500;
}

.apply-button:hover:not(:disabled) {
  background: color-mix(in oklab, var(--color-accent) 84%, var(--color-ink));
}

.command-hint,
.command-error {
  min-height: 20px;
  margin-top: 0;
  color: var(--color-muted);
  font-size: var(--text-xs);
  line-height: 1.5;
}

.command-error {
  color: var(--color-error);
}

@media (max-width: 900px) {
  .climate-title {
    align-items: flex-start;
  }

  .dial-wrap {
    max-width: 240px;
  }
}

@media (min-width: 901px) and (max-width: 1400px) {
  .dial-wrap {
    max-width: 200px;
  }
}
</style>
