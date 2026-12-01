<script setup lang="ts">
import { computed } from "vue";
import { storeToRefs } from "pinia";
import { useVehicleStore } from "../stores/vehicle";

const store = useVehicleStore();
const { lastCommand, realtimeConnected, stateVersion } = storeToRefs(store);

const commandReference = computed(() =>
  lastCommand.value
    ? lastCommand.value.commandId.slice(-8).toUpperCase()
    : "NO COMMAND",
);
</script>

<template>
  <footer class="system-bar">
    <div class="system-cluster">
      <span class="system-mark">AUTO</span>
      <span>驻车 P</span>
      <span>状态版本 {{ stateVersion.toString().padStart(2, "0") }}</span>
    </div>
    <div class="command-reference">
      <span>LAST COMMAND</span>
      <strong>{{ commandReference }}</strong>
    </div>
    <div class="system-cluster right">
      <span :class="{ 'realtime-online': realtimeConnected }">
        {{ realtimeConnected ? "REALTIME / CONNECTED" : "REALTIME / RECONNECTING" }}
      </span>
      <span class="microphone">MIC READY</span>
    </div>
  </footer>
</template>

<style scoped lang="scss">
.system-bar {
  display: grid;
  grid-template-columns: 1fr auto 1fr;
  align-items: center;
  min-height: 54px;
  padding: 0 clamp(18px, 2.2vw, 32px);
  color: var(--text-muted);
  font-family: var(--font-data);
  font-size: 0.61rem;
  letter-spacing: 0.1em;
}

.system-cluster {
  display: flex;
  gap: clamp(13px, 2vw, 28px);
  align-items: center;
}

.system-cluster.right {
  justify-content: flex-end;
}

.system-mark {
  color: var(--copper);
}

.microphone {
  color: var(--ice);
}

.realtime-online {
  color: var(--ice);
}

.command-reference {
  display: flex;
  gap: 9px;
  align-items: center;
}

.command-reference strong {
  color: var(--text-secondary);
  font-size: 0.63rem;
  font-weight: 500;
}

@media (max-width: 900px) {
  .system-bar {
    grid-template-columns: 1fr 1fr;
    row-gap: 10px;
    padding: 14px 20px;
  }

  .command-reference {
    grid-column: 1 / -1;
    grid-row: 2;
  }
}
</style>
