<script setup lang="ts">
import { computed } from "vue";
import type { VehicleState } from "../types/vehicle";

const props = defineProps<{
  vehicle: VehicleState | null;
  stateVersion: number;
  loading: boolean;
}>();

const batteryDash = computed(() => {
  const level = props.vehicle?.batteryLevel ?? 0;
  return `${level} ${100 - level}`;
});
</script>

<template>
  <section class="telemetry-panel" aria-label="车辆状态">
    <div class="panel-heading">
      <span>车辆状态</span>
      <span class="version">
        版本 {{ stateVersion.toString().padStart(2, "0") }}
      </span>
    </div>

    <div class="vehicle-identity">
      <h1>CAR-001</h1>
      <span class="connection-state" :class="{ online: vehicle?.online }">
        {{ vehicle?.online ? "在线" : loading ? "同步中" : "离线" }}
      </span>
    </div>

    <div class="speed-readout">
      <span class="speed-number">00</span>
      <div class="speed-meta">
        <span>km/h</span>
        <span>{{ vehicle?.parkingState === "PARKED" ? "驻车" : "非驻车" }}</span>
      </div>
    </div>

    <svg
      class="vehicle-line"
      viewBox="0 0 420 150"
      role="img"
      aria-label="车辆侧面轮廓与当前状态"
    >
      <path
        d="M24 105C58 87 103 79 148 78L191 42C203 32 220 27 239 27H283C306 27 327 35 342 51L365 78C384 80 398 91 402 108H379C372 90 359 81 342 81H88C71 81 58 90 51 108H24C20 107 20 106 24 105Z"
      />
      <path d="M181 76L211 43C218 35 228 31 240 31H272L286 76" />
      <circle cx="108" cy="108" r="24" />
      <circle cx="108" cy="108" r="10" />
      <circle cx="330" cy="108" r="24" />
      <circle cx="330" cy="108" r="10" />
      <path class="door-line" d="M218 76V105M299 76V104" />
    </svg>

    <div class="telemetry-grid">
      <div class="metric">
        <span class="metric-label">电量</span>
        <strong class="figure">{{ vehicle?.batteryLevel ?? "--" }}<small>%</small></strong>
        <div class="battery-track" aria-hidden="true">
          <svg viewBox="0 0 100 3" preserveAspectRatio="none">
            <line x1="0" y1="1.5" x2="100" y2="1.5" />
            <line
              class="charge"
              x1="0"
              y1="1.5"
              x2="100"
              y2="1.5"
              pathLength="100"
              :stroke-dasharray="batteryDash"
            />
          </svg>
        </div>
      </div>

      <div class="metric">
        <span class="metric-label">续航</span>
        <strong class="figure">356<small>km</small></strong>
        <span class="metric-footnote">模拟续航</span>
      </div>

      <div class="metric">
        <span class="metric-label">车门</span>
        <strong>{{ vehicle?.doors.locked ? "已锁定" : "已解锁" }}</strong>
        <span class="metric-footnote">四门状态</span>
      </div>

      <div class="metric">
        <span class="metric-label">座椅通风</span>
        <strong class="figure">
          {{ vehicle?.seat.ventilation ?? "--" }}<small>档</small>
        </strong>
        <span class="metric-footnote">当前档位</span>
      </div>
    </div>
  </section>
</template>

<style scoped lang="scss">
.telemetry-panel {
  min-height: 0;
  display: flex;
  flex-direction: column;
  padding: var(--space-lg);
  border-radius: var(--radius-card);
  background: var(--color-paper-2);
  overflow: clip;
}

.panel-heading,
.vehicle-identity,
.metric-footnote {
  font-family: var(--font-body);
}

.panel-heading {
  display: flex;
  justify-content: space-between;
  gap: var(--space-sm);
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.version {
  color: var(--color-ink-2);
  font-family: var(--font-outlier);
  font-variant-numeric: tabular-nums;
}

.vehicle-identity {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: var(--space-md);
  margin-top: var(--space-xl);
}

h1 {
  font-family: var(--font-display);
  font-size: clamp(2.75rem, 4vw, 4.25rem);
  font-weight: 400;
  letter-spacing: var(--tracking-display);
  line-height: 0.92;
}

.connection-state {
  display: inline-flex;
  min-height: var(--control-height);
  align-items: center;
  padding-inline: var(--space-sm);
  border: 1px solid var(--color-rule-2);
  border-radius: var(--radius-pill);
  color: var(--color-muted);
  font-size: var(--text-xs);
  white-space: nowrap;
}

.connection-state.online {
  color: var(--color-live);
}

.speed-readout {
  display: flex;
  align-items: flex-end;
  gap: var(--space-sm);
  margin-top: auto;
}

.speed-number {
  font-family: var(--font-display);
  font-size: clamp(4rem, 6vw, 6.5rem);
  font-weight: 400;
  font-variant-numeric: tabular-nums;
  letter-spacing: -0.04em;
  line-height: 0.78;
}

.speed-meta {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
  padding-bottom: var(--space-2xs);
  color: var(--color-muted);
  font-family: var(--font-outlier);
  font-size: var(--text-xs);
}

.vehicle-line {
  width: 100%;
  margin: var(--space-xs) 0 0;
  fill: color-mix(in oklab, var(--color-accent) 4%, transparent);
  stroke: var(--color-accent);
  stroke-width: 1.2;
  stroke-linecap: round;
}

.door-line {
  fill: none;
  opacity: 0.5;
}

.telemetry-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-md) var(--space-lg);
  margin-top: var(--space-md);
  padding-top: var(--space-md);
  border-top: 1px solid var(--color-rule);
}

.metric {
  display: flex;
  flex-direction: column;
  gap: var(--space-2xs);
  min-width: 0;
}

.metric-label {
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.metric strong {
  font-size: var(--text-lg);
  font-weight: 500;
}

.metric .figure {
  font-family: var(--font-display);
  font-size: var(--text-2xl);
  font-weight: 400;
}

.metric small {
  margin-left: var(--space-2xs);
  color: var(--color-muted);
  font-family: var(--font-body);
  font-size: var(--text-xs);
}

.metric-footnote {
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.battery-track {
  width: 100%;
  margin-top: var(--space-2xs);
}

.battery-track svg {
  width: 100%;
  height: var(--space-xs);
  overflow: visible;
}

.battery-track line {
  stroke: var(--color-rule-2);
  stroke-width: 1.5;
}

.battery-track .charge {
  stroke: var(--color-live);
  stroke-width: 2;
  stroke-linecap: round;
}

@media (max-width: 900px) {
  .vehicle-identity,
  .speed-readout {
    margin-top: var(--space-lg);
  }
}
</style>
