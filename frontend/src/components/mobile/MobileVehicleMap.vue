<script setup lang="ts">
import { computed } from "vue";
import type { VehicleState } from "../../types/vehicle";

const props = defineProps<{
  vehicle: VehicleState | null;
}>();

const accent = computed(() => {
  if (props.vehicle?.ambientLight.power) {
    return props.vehicle.ambientLight.color;
  }
  return "var(--color-accent)";
});
</script>

<template>
  <div
    class="vehicle-map"
    :class="{
      locked: vehicle?.doors.locked,
      'climate-on': vehicle?.climate.power,
    }"
    :style="{ '--vehicle-accent': accent }"
  >
    <div class="direction north">N</div>
    <svg
      viewBox="0 0 220 390"
      role="img"
      :aria-label="`车辆俯视状态，空调${vehicle?.climate.power ? '开启' : '关闭'}，车门${vehicle?.doors.locked ? '已锁定' : '已解锁'}`"
    >
      <path
        class="body"
        d="M62 24C83 9 137 9 158 24C176 37 185 69 187 111L194 231C196 280 186 331 165 355C143 378 77 378 55 355C34 331 24 280 26 231L33 111C35 69 44 37 62 24Z"
      />
      <path class="glass" d="M60 70C78 57 142 57 160 70L168 107H52Z" />
      <path class="glass" d="M51 119H169L165 193H55Z" />
      <path class="glass rear" d="M53 245H167L161 296C143 309 77 309 59 296Z" />
      <path class="pillar" d="M37 112H61L55 193H33Z" />
      <path class="pillar" d="M159 112H183L187 193H165Z" />
      <path class="centerline" d="M110 43V340" />
      <rect class="wheel" x="13" y="82" width="17" height="59" rx="8" />
      <rect class="wheel" x="190" y="82" width="17" height="59" rx="8" />
      <rect class="wheel" x="13" y="265" width="17" height="59" rx="8" />
      <rect class="wheel" x="190" y="265" width="17" height="59" rx="8" />
      <path class="light" d="M58 28C68 22 81 19 93 18" />
      <path class="light" d="M127 18C139 19 152 22 162 28" />
      <circle class="sensor" cx="110" cy="82" r="4" />
      <circle class="sensor" cx="110" cy="274" r="4" />
    </svg>
    <span class="axis-label front">前</span>
    <span class="axis-label rear">后</span>
  </div>
</template>

<style scoped lang="scss">
.vehicle-map {
  position: relative;
  width: min(62vw, 235px);
  aspect-ratio: 0.61;
  display: grid;
  place-items: center;
}

.vehicle-map svg {
  position: relative;
  z-index: 2;
  width: 100%;
  overflow: visible;
}

.body {
  fill: color-mix(in oklab, var(--color-accent) 8%, transparent);
  stroke: var(--color-rule-2);
  stroke-width: 1.3;
}

.glass {
  fill: color-mix(in oklab, var(--color-ink) 8%, transparent);
  stroke: var(--color-rule-2);
  stroke-width: 1;
}

.glass.rear {
  fill: color-mix(in oklab, var(--color-ink) 4%, transparent);
}

.pillar,
.centerline {
  fill: none;
  stroke: var(--color-rule);
  stroke-width: 1;
}

.wheel {
  fill: var(--color-paper);
  stroke: var(--color-rule-2);
  stroke-width: 1;
}

.light {
  fill: none;
  stroke: var(--vehicle-accent);
  stroke-width: 2.2;
  stroke-linecap: round;
  opacity: 0.78;
}

.sensor {
  fill: var(--vehicle-accent);
  opacity: 0.52;
}

.locked :deep(.body) {
  stroke: var(--color-live);
}

.axis-label,
.direction {
  position: absolute;
  z-index: 3;
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.axis-label {
  left: 50%;
  transform: translateX(-50%);
}

.axis-label.front {
  top: 1%;
}

.axis-label.rear {
  bottom: 1%;
}

.direction {
  top: -4%;
  right: 0;
  color: var(--color-accent);
}
</style>
