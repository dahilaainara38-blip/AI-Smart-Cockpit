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
      <span>VEHICLE TELEMETRY</span>
      <span class="version">STATE / {{ stateVersion.toString().padStart(2, "0") }}</span>
    </div>

    <div class="vehicle-identity">
      <div>
        <p class="eyebrow">SIMULATED VEHICLE</p>
        <h1>CAR-001</h1>
      </div>
      <span
        class="connection-state"
        :class="{ online: vehicle?.online }"
      >
        {{ vehicle?.online ? "ONLINE" : loading ? "SYNCING" : "OFFLINE" }}
      </span>
    </div>

    <div class="speed-readout">
      <span class="speed-number">00</span>
      <div class="speed-meta">
        <span>KM/H</span>
        <span>{{ vehicle?.parkingState ?? "UNKNOWN" }}</span>
      </div>
    </div>

    <svg
      class="vehicle-line"
      viewBox="0 0 420 150"
      role="img"
      aria-label="车辆侧面轮廓"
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
        <span class="metric-label">BATTERY</span>
        <strong>{{ vehicle?.batteryLevel ?? "--" }}<small>%</small></strong>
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
        <span class="metric-label">RANGE</span>
        <strong>356<small>km</small></strong>
        <span class="metric-footnote">模拟续航</span>
      </div>

      <div class="metric">
        <span class="metric-label">DOORS</span>
        <strong>{{ vehicle?.doors.locked ? "LOCKED" : "OPEN" }}</strong>
        <span class="metric-footnote">四门状态</span>
      </div>

      <div class="metric">
        <span class="metric-label">SEAT AIR</span>
        <strong>
          {{ vehicle?.seat.ventilation ?? "--" }}<small>LV</small>
        </strong>
        <span class="metric-footnote">座椅通风</span>
      </div>
    </div>
  </section>
</template>

<style scoped lang="scss">
.telemetry-panel {
  min-height: 0;
  display: flex;
  flex-direction: column;
  padding: clamp(18px, 2.2vw, 32px);
  border: 1px solid var(--line);
  border-radius: 28px 8px 8px 28px;
  background:
    linear-gradient(160deg, rgb(255 255 255 / 4%), transparent 38%),
    var(--panel);
  overflow: hidden;
}

.panel-heading,
.vehicle-identity,
.metric-footnote {
  font-family: var(--font-data);
}

.panel-heading {
  display: flex;
  justify-content: space-between;
  color: var(--text-muted);
  font-size: 0.68rem;
  letter-spacing: 0.13em;
}

.version {
  color: var(--ice);
}

.vehicle-identity {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  margin-top: clamp(26px, 5vh, 58px);
}

.eyebrow {
  margin: 0 0 8px;
  color: var(--copper);
  font-size: 0.65rem;
  letter-spacing: 0.17em;
}

h1 {
  margin: 0;
  font-family: var(--font-display);
  font-size: clamp(2.4rem, 4.2vw, 4.8rem);
  font-stretch: condensed;
  font-weight: 600;
  letter-spacing: -0.05em;
  line-height: 0.9;
}

.connection-state {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  margin-top: 4px;
  color: var(--text-muted);
  font-size: 0.64rem;
  letter-spacing: 0.12em;
}

.connection-state::before {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
  content: "";
}

.connection-state.online {
  color: var(--mint);
}

.speed-readout {
  display: flex;
  align-items: flex-end;
  gap: 12px;
  margin-top: auto;
}

.speed-number {
  font-family: var(--font-display);
  font-size: clamp(4rem, 7vw, 8rem);
  font-weight: 300;
  letter-spacing: -0.09em;
  line-height: 0.75;
}

.speed-meta {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding-bottom: 5px;
  color: var(--text-muted);
  font-family: var(--font-data);
  font-size: 0.64rem;
  letter-spacing: 0.1em;
}

.vehicle-line {
  width: 100%;
  margin: -4px 0 -2px;
  fill: rgb(151 209 202 / 5%);
  stroke: var(--ice);
  stroke-width: 1.2;
  stroke-linecap: round;
  filter: drop-shadow(0 0 12px rgb(112 193 188 / 15%));
}

.door-line {
  fill: none;
  opacity: 0.45;
}

.telemetry-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 14px 18px;
  padding-top: 16px;
  border-top: 1px solid var(--line);
}

.metric {
  display: flex;
  flex-direction: column;
  gap: 5px;
  min-width: 0;
}

.metric-label {
  color: var(--text-muted);
  font-family: var(--font-data);
  font-size: 0.6rem;
  letter-spacing: 0.1em;
}

.metric strong {
  font-family: var(--font-display);
  font-size: clamp(1.05rem, 1.4vw, 1.5rem);
  font-weight: 500;
}

.metric small {
  margin-left: 2px;
  color: var(--text-muted);
  font-size: 0.55em;
}

.metric-footnote {
  color: var(--text-muted);
  font-size: 0.6rem;
}

.battery-track {
  width: 100%;
  margin-top: 3px;
}

.battery-track svg {
  width: 100%;
  height: 8px;
  overflow: visible;
}

.battery-track line {
  stroke: rgb(255 255 255 / 10%);
  stroke-width: 1.5;
}

.battery-track .charge {
  stroke: var(--mint);
  stroke-width: 2;
  stroke-linecap: round;
}

@media (max-width: 900px) {
  .telemetry-panel {
    border-radius: 24px;
  }

  .vehicle-identity,
  .speed-readout {
    margin-top: 24px;
  }
}
</style>
