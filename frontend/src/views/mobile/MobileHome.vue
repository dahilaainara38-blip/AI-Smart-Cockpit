<script setup lang="ts">
import { computed, onBeforeUnmount, ref } from "vue";
import { RouterLink } from "vue-router";
import { storeToRefs } from "pinia";
import MobileVehicleMap from "../../components/mobile/MobileVehicleMap.vue";
import { useVehicleStore } from "../../stores/vehicle";

const vehicleStore = useVehicleStore();
const {
  commandPending,
  lastCommand,
  realtimeConnected,
  state,
} = storeToRefs(vehicleStore);

const unlockArmed = ref(false);
let unlockTimer: number | undefined;

const greeting = computed(() => {
  const hour = new Date().getHours();
  if (hour < 6) {
    return "夜间好";
  }
  if (hour < 12) {
    return "早上好";
  }
  if (hour < 18) {
    return "下午好";
  }
  return "晚上好";
});

const estimatedRange = computed(() =>
  Math.round((state.value?.batteryLevel ?? 0) * 4.56),
);

const maximumWindowOpening = computed(() =>
  Math.max(0, ...Object.values(state.value?.windows.positions ?? {})),
);

const doorActionLabel = computed(() => {
  if (!state.value?.doors.locked) {
    return "锁定车门";
  }
  return unlockArmed.value ? "再次点击解锁" : "车门已锁定";
});

const commandReference = computed(() =>
  lastCommand.value
    ? lastCommand.value.commandId.slice(-8).toUpperCase()
    : "暂无指令",
);

function armUnlock() {
  unlockArmed.value = true;
  if (unlockTimer) {
    window.clearTimeout(unlockTimer);
  }
  unlockTimer = window.setTimeout(() => {
    unlockArmed.value = false;
  }, 5_000);
}

async function toggleDoor() {
  if (!state.value || commandPending.value) {
    return;
  }
  if (!state.value.doors.locked) {
    await vehicleStore.sendCommand("SET_DOOR_LOCK", { locked: true });
    return;
  }
  if (!unlockArmed.value) {
    armUnlock();
    return;
  }
  unlockArmed.value = false;
  if (unlockTimer) {
    window.clearTimeout(unlockTimer);
  }
  await vehicleStore.sendCommand("SET_DOOR_LOCK", { locked: false });
}

async function toggleClimate() {
  if (!state.value || commandPending.value) {
    return;
  }
  await vehicleStore.sendCommand("SET_CLIMATE_POWER", {
    power: !state.value.climate.power,
  });
}

onBeforeUnmount(() => {
  if (unlockTimer) {
    window.clearTimeout(unlockTimer);
  }
});
</script>

<template>
  <div class="mobile-home">
    <section class="home-intro">
      <p>{{ greeting }}，车辆已准备</p>
      <h1>远程车钥匙</h1>
      <span>车辆操作会在虚拟汽车执行后同步到所有页面。</span>
    </section>

    <section class="vehicle-stage" aria-label="车辆实时状态">
      <div class="stage-meta">
        <span>CAR-001</span>
        <span :class="{ online: realtimeConnected }">
          {{ realtimeConnected ? "实时连接" : "恢复连接中" }}
        </span>
      </div>

      <MobileVehicleMap :vehicle="state" />

      <div class="status-orbit" aria-label="车辆摘要">
        <div class="orbit-item battery">
          <span>电量</span>
          <strong class="figure">
            {{ state?.batteryLevel ?? "--" }}<small>%</small>
          </strong>
        </div>
        <div class="orbit-item range">
          <span>预计续航</span>
          <strong class="figure">
            {{ estimatedRange }}<small>km</small>
          </strong>
        </div>
        <div class="orbit-item climate">
          <span>座舱</span>
          <strong class="figure">
            {{ state?.climate.power ? `${state.climate.temperature}°` : "关闭" }}
          </strong>
        </div>
        <div class="orbit-item security">
          <span>门锁</span>
          <strong>{{ state?.doors.locked ? "已锁定" : "已解锁" }}</strong>
        </div>
      </div>

      <div class="parking-line">
        <span>驻车 P</span>
        <span>车窗 {{ maximumWindowOpening }}%</span>
        <span>座椅通风 {{ state?.seat.ventilation ?? 0 }} 档</span>
      </div>
    </section>

    <section class="quick-actions" aria-label="快捷控制">
      <button
        class="quick-action"
        type="button"
        :class="{ armed: unlockArmed }"
        :disabled="commandPending"
        @click="toggleDoor"
      >
        <span class="action-icon" aria-hidden="true">
          <svg viewBox="0 0 24 24">
            <rect x="5" y="10" width="14" height="10" rx="2" />
            <path
              :d="state?.doors.locked
                ? 'M8 10V7a4 4 0 0 1 8 0v3'
                : 'M8 10V7a4 4 0 0 1 7.5-2'"
            />
          </svg>
        </span>
        <span>
          <small>{{ unlockArmed ? "安全确认" : "门锁" }}</small>
          <strong>{{ doorActionLabel }}</strong>
        </span>
      </button>

      <button
        class="quick-action"
        type="button"
        :disabled="commandPending"
        @click="toggleClimate"
      >
        <span class="action-icon climate-icon" aria-hidden="true">
          <svg viewBox="0 0 24 24">
            <path d="M12 3v18M4.2 7.5l15.6 9M4.2 16.5l15.6-9" />
            <circle cx="12" cy="12" r="3" />
          </svg>
        </span>
        <span>
          <small>空调</small>
          <strong>
            {{ commandPending ? "执行中" : state?.climate.power ? "关闭空调" : "启动空调" }}
          </strong>
        </span>
      </button>
    </section>

    <RouterLink class="open-control" to="/mobile/control">
      <span>
        <small>全部控制</small>
        <strong>调节温度、车窗与氛围灯</strong>
      </span>
      <b>进入</b>
    </RouterLink>

    <section class="last-command">
      <div>
        <span>最近一次操作</span>
        <strong>{{ lastCommand?.message ?? "还没有远程操作记录" }}</strong>
      </div>
      <code>{{ commandReference }}</code>
    </section>
  </div>
</template>

<style scoped lang="scss">
/* Hallmark · waive 39b · quick-action tiles contain 44px content plus labels · vehicle drivers need a larger target while seated */
.mobile-home {
  display: flex;
  flex-direction: column;
  gap: var(--space-lg);
  padding: var(--space-sm) var(--space-md) var(--space-lg);
}

.home-intro p {
  margin-bottom: var(--space-xs);
  color: var(--color-muted);
  font-size: var(--text-sm);
}

.home-intro {
  order: 0;
}

.home-intro h1 {
  font-family: var(--font-display);
  font-size: var(--text-display-s);
  font-weight: 400;
  line-height: 1;
}

.home-intro > span {
  display: block;
  margin-top: var(--space-sm);
  color: var(--color-ink-2);
  font-size: var(--text-sm);
  line-height: 1.6;
}

.vehicle-stage {
  position: relative;
  min-height: 420px;
  display: grid;
  place-items: center;
  padding: var(--space-lg) var(--space-sm) var(--space-xl);
  border-radius: var(--radius-card);
  background-color: var(--color-paper-2);
  background-image:
    linear-gradient(var(--rule-blueprint) 1px, transparent 1px),
    linear-gradient(90deg, var(--rule-blueprint) 1px, transparent 1px);
  background-size: 48px 48px;
  overflow: clip;
  order: 2;
}

.stage-meta {
  position: absolute;
  z-index: 3;
  inset: var(--space-md) var(--space-md) auto;
  display: flex;
  justify-content: space-between;
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.stage-meta span:last-child {
  color: var(--color-accent);
}

.stage-meta span.online:last-child {
  color: var(--color-live);
}

.status-orbit {
  position: absolute;
  inset: 72px 0 64px;
  pointer-events: none;
}

.orbit-item {
  position: absolute;
  display: flex;
  flex-direction: column;
  gap: var(--space-2xs);
}

.orbit-item span {
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.orbit-item strong {
  font-size: var(--text-md);
  font-weight: 500;
}

.orbit-item .figure {
  font-family: var(--font-display);
  font-size: var(--text-xl);
  font-weight: 400;
}

.orbit-item small {
  margin-left: var(--space-2xs);
  color: var(--color-muted);
  font-family: var(--font-body);
  font-size: var(--text-xs);
}

.orbit-item.battery {
  top: 4%;
  left: 4%;
}

.orbit-item.range {
  top: 4%;
  right: 4%;
  align-items: flex-end;
}

.orbit-item.climate {
  bottom: 4%;
  left: 4%;
}

.orbit-item.security {
  right: 4%;
  bottom: 4%;
  align-items: flex-end;
}

.parking-line {
  position: absolute;
  inset: auto var(--space-md) var(--space-sm);
  display: flex;
  justify-content: space-between;
  gap: var(--space-xs);
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.quick-actions {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-sm);
  order: 1;
}

.quick-action {
  min-height: 92px;
  display: flex;
  gap: var(--space-sm);
  align-items: center;
  padding: var(--space-md);
  border: 1px solid var(--color-rule);
  border-radius: var(--radius-card);
  background: var(--color-paper-2);
  color: var(--color-ink);
  text-align: left;
}

.quick-action:hover:not(:disabled) {
  border-color: var(--color-rule-2);
  background: var(--color-paper-3);
}

.quick-action:disabled {
  border-color: var(--color-rule);
  background: var(--color-paper);
  color: var(--color-muted);
  cursor: not-allowed;
  opacity: 0.55;
}

.quick-action.armed {
  border-color: var(--color-accent);
  background: var(--warning-surface);
}

.quick-action > span:last-child {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
}

.quick-action small {
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.quick-action strong {
  font-size: var(--text-sm);
  font-weight: 500;
  line-height: 1.4;
}

.action-icon {
  flex: 0 0 44px;
  width: 44px;
  height: 44px;
  display: grid;
  place-items: center;
  border: 1px solid var(--color-rule-2);
  border-radius: 50%;
  color: var(--color-live);
}

.action-icon svg {
  width: 22px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.5;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.climate-icon {
  color: var(--color-accent);
}

.open-control {
  min-height: 76px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-md);
  padding: var(--space-md);
  border-radius: var(--radius-card);
  background: var(--color-paper-2);
  color: inherit;
  text-decoration: none;
  order: 3;
}

.open-control:hover {
  background: var(--color-paper-3);
}

.open-control > span {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
}

.open-control small {
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.open-control strong {
  font-size: var(--text-sm);
  font-weight: 500;
}

.open-control b {
  color: var(--color-accent);
  font-size: var(--text-sm);
  font-weight: 500;
  white-space: nowrap;
}

.last-command {
  display: flex;
  justify-content: space-between;
  gap: var(--space-md);
  padding-top: var(--space-sm);
  border-top: 1px solid var(--color-rule);
  order: 4;
}

.last-command > div {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
}

.last-command span {
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.last-command strong {
  overflow: hidden;
  color: var(--color-ink-2);
  font-size: var(--text-sm);
  font-weight: 400;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.last-command code {
  color: var(--color-accent);
  font-family: var(--font-outlier);
  font-size: var(--text-xs);
  white-space: nowrap;
}

@media (max-height: 740px) {
  .vehicle-stage {
    min-height: 380px;
  }

  .home-intro > span {
    display: none;
  }
}
</style>
