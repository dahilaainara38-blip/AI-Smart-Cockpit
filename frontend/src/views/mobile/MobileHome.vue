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
    : "NO COMMAND",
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
      <span>操作会在虚拟汽车实际执行后同步到所有页面</span>
    </section>

    <section class="vehicle-stage" aria-label="车辆实时状态">
      <div class="stage-meta">
        <span>CAR-001</span>
        <span :class="{ online: realtimeConnected }">
          {{ realtimeConnected ? "LIVE" : "RECONNECTING" }}
        </span>
      </div>

      <MobileVehicleMap :vehicle="state" />

      <div class="status-orbit" aria-label="车辆摘要">
        <div class="orbit-item battery">
          <span>电量</span>
          <strong>{{ state?.batteryLevel ?? "--" }}<small>%</small></strong>
        </div>
        <div class="orbit-item range">
          <span>预计续航</span>
          <strong>{{ estimatedRange }}<small>km</small></strong>
        </div>
        <div class="orbit-item climate">
          <span>座舱</span>
          <strong>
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
        <span class="action-icon lock-icon" aria-hidden="true">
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
          <small>{{ unlockArmed ? "SECURITY CHECK" : "DOOR LOCK" }}</small>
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
          <small>CLIMATE</small>
          <strong>
            {{ commandPending ? "执行中" : state?.climate.power ? "关闭空调" : "启动空调" }}
          </strong>
        </span>
      </button>
    </section>

    <RouterLink class="open-control" to="/mobile/control">
      <span>
        <small>FULL REMOTE CONTROL</small>
        <strong>调节温度、车窗与氛围灯</strong>
      </span>
      <b>↗</b>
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
.mobile-home {
  display: flex;
  flex-direction: column;
  gap: 18px;
  padding: 10px 20px 24px;
}

.home-intro p,
.home-intro > span,
.stage-meta,
.orbit-item span,
.orbit-item small,
.parking-line,
.quick-action small,
.open-control small,
.last-command span,
.last-command code {
  font-family: var(--font-data);
}

.home-intro p {
  margin: 0 0 8px;
  color: var(--mobile-muted);
  font-size: 0.63rem;
  letter-spacing: 0.08em;
}

.home-intro h1 {
  margin: 0;
  font-family: var(--font-display);
  font-size: clamp(2.5rem, 13vw, 4.2rem);
  font-weight: 400;
  letter-spacing: -0.07em;
  line-height: 0.95;
}

.home-intro > span {
  display: block;
  margin-top: 10px;
  color: var(--mobile-muted);
  font-size: 0.61rem;
  line-height: 1.7;
}

.vehicle-stage {
  position: relative;
  min-height: 430px;
  display: grid;
  place-items: center;
  padding: 22px 12px 24px;
  border: 1px solid var(--mobile-line);
  border-radius: 34px 34px 14px 14px;
  background:
    linear-gradient(rgb(156 212 203 / 5%) 1px, transparent 1px),
    linear-gradient(90deg, rgb(156 212 203 / 5%) 1px, transparent 1px),
    radial-gradient(circle at 50% 44%, rgb(68 123 119 / 18%), transparent 45%),
    var(--mobile-surface);
  background-size: 30px 30px, 30px 30px, auto, auto;
  overflow: hidden;
}

.vehicle-stage::after {
  position: absolute;
  inset: 45% 11% auto;
  height: 1px;
  background: linear-gradient(90deg, transparent, rgb(142 224 193 / 22%), transparent);
  content: "";
}

.stage-meta {
  position: absolute;
  z-index: 3;
  inset: 18px 19px auto;
  display: flex;
  justify-content: space-between;
  color: var(--mobile-muted);
  font-size: 0.55rem;
  letter-spacing: 0.11em;
}

.stage-meta span:last-child {
  color: var(--mobile-copper);
}

.stage-meta span.online:last-child {
  color: var(--mobile-mint);
}

.status-orbit {
  position: absolute;
  inset: 62px 0 60px;
  pointer-events: none;
}

.orbit-item {
  position: absolute;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.orbit-item span {
  color: var(--mobile-muted);
  font-size: 0.51rem;
  letter-spacing: 0.08em;
}

.orbit-item strong {
  font-family: var(--font-display);
  font-size: 1.15rem;
  font-weight: 500;
  letter-spacing: -0.03em;
}

.orbit-item small {
  margin-left: 2px;
  color: var(--mobile-copper);
  font-size: 0.48rem;
  font-weight: 400;
}

.orbit-item.battery {
  top: 7%;
  left: 10%;
}

.orbit-item.range {
  top: 7%;
  right: 10%;
  align-items: flex-end;
}

.orbit-item.climate {
  bottom: 9%;
  left: 10%;
}

.orbit-item.security {
  right: 10%;
  bottom: 9%;
  align-items: flex-end;
}

.parking-line {
  position: absolute;
  inset: auto 22px 14px;
  display: flex;
  justify-content: space-between;
  color: var(--mobile-muted);
  font-size: 0.5rem;
  letter-spacing: 0.05em;
}

.quick-actions {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.quick-action {
  min-height: 88px;
  display: flex;
  gap: 12px;
  align-items: center;
  padding: 14px;
  border: 1px solid var(--mobile-line);
  border-radius: 20px;
  background: var(--mobile-surface);
  color: var(--mobile-ink);
  text-align: left;
}

.quick-action:disabled {
  opacity: 0.55;
}

.quick-action.armed {
  border-color: rgb(231 160 106 / 45%);
  background: rgb(85 53 34 / 22%);
}

.quick-action > span:last-child {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.quick-action small {
  color: var(--mobile-muted);
  font-size: 0.47rem;
  letter-spacing: 0.07em;
}

.quick-action strong {
  font-size: 0.82rem;
  font-weight: 500;
}

.action-icon {
  flex: 0 0 38px;
  width: 38px;
  height: 38px;
  display: grid;
  place-items: center;
  border: 1px solid var(--mobile-line);
  border-radius: 50%;
  color: var(--mobile-mint);
}

.action-icon svg {
  width: 20px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.5;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.climate-icon {
  color: var(--mobile-copper);
}

.open-control {
  min-height: 74px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 15px 18px;
  border: 1px solid rgb(142 224 193 / 17%);
  border-radius: 18px;
  background: linear-gradient(105deg, rgb(142 224 193 / 7%), transparent);
  color: inherit;
  text-decoration: none;
}

.open-control > span {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.open-control small {
  color: var(--mobile-mint);
  font-size: 0.49rem;
  letter-spacing: 0.08em;
}

.open-control strong {
  font-size: 0.82rem;
  font-weight: 500;
}

.open-control b {
  color: var(--mobile-mint);
  font-size: 1.2rem;
  font-weight: 400;
}

.last-command {
  display: flex;
  justify-content: space-between;
  gap: 18px;
  padding: 2px 2px 0;
}

.last-command > div {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.last-command span {
  color: var(--mobile-muted);
  font-size: 0.52rem;
}

.last-command strong {
  overflow: hidden;
  color: #a9beba;
  font-size: 0.72rem;
  font-weight: 400;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.last-command code {
  color: var(--mobile-copper);
  font-size: 0.56rem;
}

@media (max-height: 740px) {
  .vehicle-stage {
    min-height: 385px;
  }

  .home-intro > span {
    display: none;
  }
}
</style>
