<script setup lang="ts">
import { computed } from "vue";
import { storeToRefs } from "pinia";
import { useVehicleStore } from "../stores/vehicle";

const store = useVehicleStore();
const { lastCommand, realtimeConnected, stateVersion } = storeToRefs(store);

const commandReference = computed(() =>
  lastCommand.value
    ? lastCommand.value.commandId.slice(-8).toUpperCase()
    : "暂无",
);
</script>

<template>
  <footer class="system-bar">
    <div class="system-cluster">
      <span class="system-mark">自动</span>
      <span>驻车 P</span>
      <span>状态版本 {{ stateVersion.toString().padStart(2, "0") }}</span>
    </div>
    <div class="command-reference">
      <span>最近指令</span>
      <strong>{{ commandReference }}</strong>
    </div>
    <div class="system-cluster right">
      <span :class="{ 'realtime-online': realtimeConnected }">
        {{ realtimeConnected ? "实时连接" : "正在重连" }}
      </span>
      <span class="microphone">语音可用</span>
    </div>
  </footer>
</template>

<style scoped lang="scss">
.system-bar {
  display: grid;
  grid-template-columns: 1fr auto 1fr;
  align-items: center;
  min-height: 54px;
  padding-inline: var(--space-lg);
  color: var(--text-muted);
  font-size: var(--text-xs);
}

.system-cluster {
  display: flex;
  gap: var(--space-lg);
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
  gap: var(--space-xs);
  align-items: center;
}

.command-reference strong {
  color: var(--text-secondary);
  font-family: var(--font-data);
  font-size: var(--text-xs);
  font-weight: 400;
}

@media (max-width: 900px) {
  .system-bar {
    grid-template-columns: 1fr 1fr;
    row-gap: var(--space-sm);
    padding: var(--space-md);
  }

  .command-reference {
    grid-column: 1 / -1;
    grid-row: 2;
  }
}
</style>
