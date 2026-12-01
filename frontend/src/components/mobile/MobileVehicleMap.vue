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
  return "#8ee0c1";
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
    <div class="vehicle-halo" aria-hidden="true"></div>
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
    <span class="axis-label front">FRONT</span>
    <span class="axis-label rear">REAR</span>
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
  fill: rgb(91 136 131 / 8%);
  stroke: rgb(173 220 211 / 46%);
  stroke-width: 1.3;
}

.glass {
  fill: rgb(101 176 170 / 9%);
  stroke: rgb(183 228 219 / 29%);
  stroke-width: 1;
}

.glass.rear {
  fill: rgb(101 176 170 / 5%);
}

.pillar,
.centerline {
  fill: none;
  stroke: rgb(183 228 219 / 13%);
  stroke-width: 1;
}

.wheel {
  fill: #0a1214;
  stroke: rgb(173 220 211 / 20%);
  stroke-width: 1;
}

.light {
  fill: none;
  stroke: var(--vehicle-accent);
  stroke-width: 2.2;
  stroke-linecap: round;
  filter: drop-shadow(0 0 5px var(--vehicle-accent));
  opacity: 0.78;
}

.sensor {
  fill: var(--vehicle-accent);
  opacity: 0.52;
}

.vehicle-halo {
  position: absolute;
  inset: 9% 13%;
  border-radius: 48%;
  background: radial-gradient(circle, rgb(104 196 183 / 11%), transparent 68%);
  filter: blur(16px);
}

.climate-on .vehicle-halo {
  background: radial-gradient(circle, color-mix(in srgb, var(--vehicle-accent) 16%, transparent), transparent 68%);
}

.locked :deep(.body) {
  stroke: rgb(142 224 193 / 54%);
}

.axis-label,
.direction {
  position: absolute;
  z-index: 3;
  color: #64817e;
  font-family: var(--font-data);
  font-size: 0.48rem;
  letter-spacing: 0.13em;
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
  color: #e7a06a;
}
</style>
