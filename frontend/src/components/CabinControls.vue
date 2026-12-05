<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from "vue";
import { storeToRefs } from "pinia";
import { useVehicleStore } from "../stores/vehicle";

const COLORS = [
  { name: "冰川青", value: "#83C7C1" },
  { name: "暖铜", value: "#DC955D" },
  { name: "钴蓝", value: "#4A90E2" },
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
        <span>车窗</span>
        <strong>全部车窗开度</strong>
      </div>
      <b class="figure">{{ windowPercent }}<small>%</small></b>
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
      class="quiet-action"
      type="button"
      :disabled="commandPending"
      @click="applyWindow"
    >
      应用车窗开度
    </button>

    <div class="section-title ambient-title">
      <div>
        <span>氛围灯</span>
        <strong>颜色与亮度</strong>
      </div>
      <button
        class="power-toggle"
        :class="{ active: state?.ambientLight.power }"
        type="button"
        :disabled="commandPending"
        @click="toggleAmbient"
      >
        {{ state?.ambientLight.power ? "开启" : "关闭" }}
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
      <span>亮度</span>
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
      <b class="figure">{{ brightness }}</b>
    </div>

    <div class="door-line">
      <div>
        <span>车门安全</span>
        <strong>
          {{ state?.doors.locked ? "车门已锁定" : "车门已解锁" }}
        </strong>
      </div>
      <button
        class="quiet-action"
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
  gap: var(--space-md);
  padding-top: var(--space-lg);
}

.section-title,
.door-line,
.brightness-line {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: var(--space-sm);
}

.section-title > div,
.door-line > div {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
}

.section-title span,
.door-line span,
.brightness-line span {
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.section-title strong,
.door-line strong {
  font-size: var(--text-md);
  font-weight: 500;
}

.section-title > b {
  color: var(--color-accent);
  font-family: var(--font-display);
  font-size: var(--text-2xl);
  font-weight: 400;
}

.section-title small {
  color: var(--color-muted);
  font-family: var(--font-body);
  font-size: var(--text-xs);
}

.window-visual {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--space-xs);
  min-height: 80px;
  padding: var(--space-sm);
  border-radius: var(--radius-card);
  background: var(--color-paper-3);
}

.window-visual i {
  position: relative;
  min-height: 56px;
  overflow: clip;
  border: 1px solid var(--color-rule-2);
  border-radius: var(--space-xs);
}

.window-visual i::after {
  position: absolute;
  inset: auto 0 0;
  height: var(--opening);
  background: color-mix(in oklab, var(--color-accent) 24%, transparent);
  content: "";
}

.range {
  width: 100%;
  min-height: var(--hit-target);
  accent-color: var(--color-accent);
}

.quiet-action,
.power-toggle {
  min-height: var(--hit-target);
  padding-inline: var(--space-md);
  border: 1px solid var(--color-rule-2);
  border-radius: var(--radius-pill);
  background: transparent;
  color: var(--color-ink);
  font-size: var(--text-sm);
  white-space: nowrap;
}

.quiet-action:hover:not(:disabled),
.power-toggle:hover:not(:disabled) {
  background: var(--color-paper-3);
}

.quiet-action:disabled,
.power-toggle:disabled {
  border-color: var(--color-rule);
  background: var(--color-paper-2);
  color: var(--color-muted);
  cursor: not-allowed;
  opacity: 0.55;
}

.power-toggle.active,
.quiet-action.armed {
  border-color: var(--color-accent);
  color: var(--color-accent);
}

.ambient-title {
  padding-top: var(--space-md);
  border-top: 1px solid var(--color-rule);
}

.color-row {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: var(--space-xs);
}

.color-row button {
  min-height: var(--hit-target);
  display: inline-flex;
  gap: var(--space-xs);
  align-items: center;
  justify-content: center;
  padding-inline: var(--space-xs);
  border: 1px solid var(--color-rule-2);
  border-radius: var(--radius-pill);
  background: transparent;
  color: var(--color-ink-2);
  font-size: var(--text-xs);
  white-space: nowrap;
}

.color-row button:hover:not(:disabled),
.color-row button.selected {
  border-color: var(--color-accent);
}

.color-row i {
  width: var(--space-sm);
  height: var(--space-sm);
  border-radius: 50%;
  background: var(--swatch);
}

.brightness-line b {
  min-width: 2.5ch;
  color: var(--color-ink-2);
  font-family: var(--font-outlier);
  font-size: var(--text-sm);
  text-align: right;
}

.door-line {
  margin-top: auto;
  padding-top: var(--space-md);
  border-top: 1px solid var(--color-rule);
}
</style>
