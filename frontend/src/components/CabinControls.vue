<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from "vue";
import { storeToRefs } from "pinia";
import { useVehicleStore } from "../stores/vehicle";

const COLORS = [
  { name: "ICE", value: "#83C7C1" },
  { name: "COPPER", value: "#DC955D" },
  { name: "COBALT", value: "#4A90E2" },
];

const store = useVehicleStore();
const { state, commandPending } = storeToRefs(store);
const windowPercent = ref(0);
const brightness = ref(40);
const unlockArmed = ref(false);
let unlockTimer: number | undefined;

watch(
  () => state.value?.windows.positions.FRONT_LEFT,
  (percent) => {
    if (typeof percent === "number") {
      windowPercent.value = percent;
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

const doorActionLabel = computed(() => {
  if (!state.value?.doors.locked) {
    return "锁定车门";
  }
  return unlockArmed.value ? "再次点击确认解锁" : "请求解锁";
});

onBeforeUnmount(() => {
  if (unlockTimer) {
    window.clearTimeout(unlockTimer);
  }
});

async function applyWindow() {
  await store.sendCommand("SET_WINDOW_POSITION", {
    position: "ALL",
    percent: windowPercent.value,
  });
}

async function toggleAmbient() {
  await store.sendCommand("SET_AMBIENT_LIGHT", {
    power: !state.value?.ambientLight.power,
    color: state.value?.ambientLight.color ?? COLORS[0].value,
    brightness: brightness.value,
  });
}

async function chooseColor(color: string) {
  await store.sendCommand("SET_AMBIENT_LIGHT", {
    power: true,
    color,
    brightness: brightness.value,
  });
}

async function applyBrightness() {
  await store.sendCommand("SET_AMBIENT_LIGHT", {
    power: state.value?.ambientLight.power ?? false,
    color: state.value?.ambientLight.color ?? COLORS[0].value,
    brightness: brightness.value,
  });
}

async function toggleDoorLock() {
  if (!state.value?.doors.locked) {
    await store.sendCommand("SET_DOOR_LOCK", { locked: true });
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
  await store.sendCommand("SET_DOOR_LOCK", { locked: false });
}
</script>

<template>
  <div class="cabin-controls">
    <div class="section-title">
      <div>
        <span>WINDOW SYSTEM</span>
        <strong>车窗开度</strong>
      </div>
      <b>{{ windowPercent }}<small>%</small></b>
    </div>

    <div class="window-visual" aria-hidden="true">
      <i
        v-for="item in 4"
        :key="item"
        :style="{ '--opening': `${windowPercent}%` }"
      ></i>
    </div>

    <input
      v-model.number="windowPercent"
      class="range"
      type="range"
      min="0"
      max="100"
      step="5"
      aria-label="全部车窗开度"
    />

    <button
      class="compact-action"
      type="button"
      :disabled="commandPending"
      @click="applyWindow"
    >
      应用车窗开度
    </button>

    <div class="section-rule"></div>

    <div class="section-title ambient-title">
      <div>
        <span>AMBIENT LIGHT</span>
        <strong>氛围灯</strong>
      </div>
      <button
        class="power-toggle"
        :class="{ active: state?.ambientLight.power }"
        type="button"
        :disabled="commandPending"
        @click="toggleAmbient"
      >
        {{ state?.ambientLight.power ? "ON" : "OFF" }}
      </button>
    </div>

    <div class="color-row">
      <button
        v-for="color in COLORS"
        :key="color.value"
        type="button"
        :class="{
          selected: state?.ambientLight.color.toUpperCase() === color.value,
        }"
        :style="{ '--swatch': color.value }"
        :disabled="commandPending"
        :aria-label="`设置氛围灯颜色 ${color.name}`"
        @click="chooseColor(color.value)"
      >
        <i></i>{{ color.name }}
      </button>
    </div>

    <div class="brightness-line">
      <span>BRIGHTNESS</span>
      <input
        v-model.number="brightness"
        class="range"
        type="range"
        min="0"
        max="100"
        step="10"
        aria-label="氛围灯亮度"
        @change="applyBrightness"
      />
      <b>{{ brightness }}</b>
    </div>

    <div class="section-rule"></div>

    <div class="door-line">
      <div>
        <span>DOOR SECURITY</span>
        <strong>
          {{ state?.doors.locked ? "车门已锁定" : "车门已解锁" }}
        </strong>
      </div>
      <button
        type="button"
        :class="{ armed: unlockArmed }"
        :disabled="commandPending"
        @click="toggleDoorLock"
      >
        {{ doorActionLabel }}
      </button>
    </div>
  </div>
</template>

<style scoped lang="scss">
.cabin-controls {
  min-height: 0;
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 12px;
  padding-top: 18px;
}

.section-title,
.door-line,
.brightness-line {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
}

.section-title > div,
.door-line > div {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.section-title span,
.door-line span,
.brightness-line span {
  color: var(--text-muted);
  font-family: var(--font-data);
  font-size: 0.57rem;
  letter-spacing: 0.1em;
}

.section-title strong,
.door-line strong {
  font-size: 0.9rem;
  font-weight: 500;
}

.section-title b {
  font-family: var(--font-display);
  font-size: 2.2rem;
  font-weight: 300;
  letter-spacing: -0.05em;
}

.section-title small {
  margin-left: 3px;
  color: var(--copper);
  font-family: var(--font-data);
  font-size: 0.5rem;
}

.window-visual {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 5px;
  height: 42px;
  padding: 5px;
  border: 1px solid var(--line);
  border-radius: 4px;
}

.window-visual i {
  position: relative;
  overflow: hidden;
  border: 1px solid rgb(131 199 193 / 22%);
  background: rgb(8 29 32 / 70%);
}

.window-visual i::after {
  position: absolute;
  inset: auto 0 0;
  height: var(--opening);
  background: linear-gradient(to top, rgb(131 199 193 / 24%), transparent);
  transition: height 180ms ease;
  content: "";
}

.range {
  width: 100%;
  height: 3px;
  accent-color: var(--copper);
  cursor: pointer;
}

.compact-action,
.door-line button {
  min-height: 38px;
  padding: 0 14px;
  border: 1px solid var(--line-bright);
  border-radius: 4px;
  background: transparent;
  color: var(--text-secondary);
  font-size: 0.68rem;
  cursor: pointer;
}

.compact-action:hover:not(:disabled),
.door-line button:hover:not(:disabled) {
  border-color: var(--copper);
  color: var(--text-primary);
}

.section-rule {
  height: 1px;
  background: var(--line);
}

.power-toggle {
  min-width: 58px;
  min-height: 28px;
  border: 1px solid var(--line-bright);
  border-radius: 999px;
  background: transparent;
  color: var(--text-muted);
  font-family: var(--font-data);
  font-size: 0.6rem;
}

.power-toggle.active {
  border-color: var(--ice);
  color: var(--ice);
}

.color-row {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 7px;
}

.color-row button {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 7px 8px;
  border: 1px solid var(--line);
  border-radius: 4px;
  background: transparent;
  color: var(--text-muted);
  font-family: var(--font-data);
  font-size: 0.53rem;
  cursor: pointer;
}

.color-row button.selected {
  border-color: var(--swatch);
  color: var(--text-primary);
}

.color-row i {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: var(--swatch);
  box-shadow: 0 0 10px var(--swatch);
}

.brightness-line .range {
  flex: 1;
}

.brightness-line b {
  min-width: 24px;
  color: var(--text-secondary);
  font-family: var(--font-data);
  font-size: 0.6rem;
  font-weight: 500;
}

.door-line {
  margin-top: auto;
}

.door-line button {
  min-width: 128px;
}

.door-line button.armed {
  border-color: var(--copper);
  color: var(--copper);
}

button:disabled,
input:disabled {
  cursor: not-allowed;
  opacity: 0.45;
}
</style>
