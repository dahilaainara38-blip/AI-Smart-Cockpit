<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted } from "vue";
import { RouterLink, RouterView, useRoute } from "vue-router";
import { storeToRefs } from "pinia";
import { useVehicleStore } from "../stores/vehicle";

const route = useRoute();
const vehicleStore = useVehicleStore();
const {
  commandPending,
  error,
  lastCommand,
  loading,
  realtimeConnected,
  state,
  stateVersion,
} = storeToRefs(vehicleStore);

const connectionLabel = computed(() => {
  if (commandPending.value) {
    return "正在执行车辆指令";
  }
  return realtimeConnected.value ? "实时连接" : "正在恢复连接";
});

const commandLabel = computed(() => {
  if (!lastCommand.value) {
    return "等待远程操作";
  }
  return lastCommand.value.status === "SUCCEEDED"
    ? `已完成：${lastCommand.value.commandType.replaceAll("_", " ")}`
    : lastCommand.value.message;
});

onMounted(() => {
  vehicleStore.connectRealtime();
  void vehicleStore.refresh();
});

onBeforeUnmount(() => {
  vehicleStore.disconnectRealtime();
});

function navClass(path: string) {
  return {
    active:
      path === "/mobile"
        ? route.path === path
        : route.path.startsWith(path),
  };
}
</script>

<template>
  <div class="mobile-frame">
    <header class="mobile-header">
      <RouterLink class="mobile-brand" to="/mobile" aria-label="返回手机首页">
        <span class="brand-symbol">AI</span>
        <span>
          <strong>智能座舱</strong>
          <small>CAR-001 远程车钥匙</small>
        </span>
      </RouterLink>

      <button
        class="sync-button"
        type="button"
        :disabled="loading"
        aria-label="刷新车辆状态"
        @click="vehicleStore.refresh"
      >
        <svg viewBox="0 0 24 24" aria-hidden="true">
          <path d="M20 11a8 8 0 1 0-2.34 5.66M20 4v7h-7" />
        </svg>
      </button>
    </header>

    <div class="live-strip" :class="{ connected: realtimeConnected }">
      <strong>{{ connectionLabel }}</strong>
      <span>状态 {{ stateVersion.toString().padStart(2, "0") }}</span>
    </div>

    <main class="mobile-content">
      <RouterView />
    </main>

    <div class="command-receipt" aria-live="polite">
      <span>{{ commandPending ? "进行中" : "最近" }}</span>
      <strong>{{ commandLabel }}</strong>
      <span v-if="state?.parkingState === 'PARKED'">驻车</span>
    </div>

    <p v-if="error" class="global-error" role="alert">{{ error }}</p>

    <nav class="mobile-nav" aria-label="手机端主导航">
      <RouterLink to="/mobile" :class="navClass('/mobile')">
        <svg viewBox="0 0 24 24" aria-hidden="true">
          <path d="m4 10 8-6 8 6v9a1 1 0 0 1-1 1h-5v-6h-4v6H5a1 1 0 0 1-1-1z" />
        </svg>
        <span>首页</span>
      </RouterLink>
      <RouterLink to="/mobile/control" :class="navClass('/mobile/control')">
        <svg viewBox="0 0 24 24" aria-hidden="true">
          <circle cx="12" cy="12" r="3" />
          <path d="M12 3v3M12 18v3M3 12h3M18 12h3M5.64 5.64l2.12 2.12M16.24 16.24l2.12 2.12M18.36 5.64l-2.12 2.12M7.76 16.24l-2.12 2.12" />
        </svg>
        <span>控制</span>
      </RouterLink>
      <RouterLink
        to="/mobile/assistant"
        :class="navClass('/mobile/assistant')"
      >
        <svg viewBox="0 0 24 24" aria-hidden="true">
          <path d="M5 17.5V19a1 1 0 0 0 1 1h1l2.4-2.5H17a3 3 0 0 0 3-3V7a3 3 0 0 0-3-3H7a3 3 0 0 0-3 3v7.5a3 3 0 0 0 1 3Z" />
          <path d="M8 9h8M8 13h5" />
        </svg>
        <span>助手</span>
      </RouterLink>
      <RouterLink to="/mobile/memory" :class="navClass('/mobile/memory')">
        <svg viewBox="0 0 24 24" aria-hidden="true">
          <path d="M8 5a3 3 0 0 1 6 0v1a3 3 0 0 1 4 2.83V10a3 3 0 0 1 1 5.83V17a3 3 0 0 1-3 3h-6a6 6 0 0 1-6-6V9a3 3 0 0 1 4-2.83Z" />
          <path d="M9 10h6M9 14h4" />
        </svg>
        <span>记忆</span>
      </RouterLink>
    </nav>
  </div>
</template>

<style scoped lang="scss">
.mobile-frame {
  position: relative;
  width: min(100%, 30rem);
  height: 100dvh;
  max-height: 100dvh;
  min-height: 100dvh;
  margin: 0 auto;
  display: grid;
  grid-template-rows: auto auto minmax(0, 1fr) auto auto auto;
  overflow-x: clip;
  overflow-y: auto;
  scrollbar-width: none;
  color: var(--color-ink);
  background: var(--color-paper);
}

.mobile-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: var(--space-md);
  padding: calc(var(--space-md) + env(safe-area-inset-top)) var(--space-md)
    var(--space-sm);
}

.mobile-brand {
  display: flex;
  gap: var(--space-sm);
  align-items: center;
  color: inherit;
  text-decoration: none;
  white-space: nowrap;
}

.brand-symbol {
  display: grid;
  width: 40px;
  height: 40px;
  place-items: center;
  border: 1px solid var(--color-accent);
  border-radius: 50%;
  color: var(--color-accent);
  font-family: var(--font-display);
  font-size: var(--text-lg);
}

.mobile-brand > span:last-child {
  display: flex;
  flex-direction: column;
  gap: var(--space-2xs);
}

.mobile-brand strong {
  font-size: var(--text-md);
  font-weight: 500;
}

.mobile-brand small {
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.sync-button {
  display: grid;
  width: var(--hit-target);
  height: var(--hit-target);
  place-items: center;
  border: 1px solid var(--color-rule-2);
  border-radius: 50%;
  background: transparent;
  color: var(--color-ink-2);
}

.sync-button:hover:not(:disabled) {
  background: var(--color-paper-2);
  color: var(--color-ink);
}

.sync-button:disabled {
  opacity: 0.55;
}

.sync-button svg {
  width: 18px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.5;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.live-strip {
  display: flex;
  gap: var(--space-sm);
  align-items: center;
  padding: 0 var(--space-md) var(--space-sm);
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.live-strip strong {
  color: var(--color-accent);
  font-weight: 500;
}

.live-strip.connected strong {
  color: var(--color-live);
}

.live-strip > span:last-child {
  margin-left: auto;
  font-family: var(--font-outlier);
  font-variant-numeric: tabular-nums;
}

.mobile-content {
  min-height: 0;
  overflow-y: auto;
  overscroll-behavior-y: contain;
  scrollbar-width: thin;
  scrollbar-color: var(--color-rule-2) transparent;
}

.command-receipt {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  gap: var(--space-sm);
  align-items: center;
  min-height: var(--hit-target);
  padding-inline: var(--space-md);
  border-top: 1px solid var(--color-rule);
  border-bottom: 1px solid var(--color-rule);
  color: var(--color-muted);
  font-size: var(--text-xs);
  pointer-events: none;
  position: sticky;
  bottom: 64px;
  z-index: var(--z-sticky);
}

.command-receipt strong {
  overflow: hidden;
  color: var(--color-ink-2);
  font-weight: 400;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.command-receipt > span:first-child {
  color: var(--color-accent);
}

.global-error {
  margin: 0;
  padding: var(--space-sm) var(--space-md);
  color: var(--color-error);
  background: var(--color-paper-2);
  font-size: var(--text-sm);
}

.mobile-nav {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--space-2xs);
  padding: var(--space-xs) var(--space-sm)
    calc(var(--space-xs) + env(safe-area-inset-bottom));
  border-top: 1px solid var(--color-rule);
  background: var(--color-paper);
  pointer-events: none;
  position: sticky;
  bottom: 0;
  z-index: var(--z-sticky-nav);
}

.mobile-nav a {
  display: flex;
  min-height: 52px;
  flex-direction: column;
  gap: var(--space-2xs);
  align-items: center;
  justify-content: center;
  border-radius: var(--radius-card);
  color: var(--color-muted);
  font-size: var(--text-xs);
  text-decoration: none;
  pointer-events: auto;
}

.mobile-nav a:hover {
  color: var(--color-ink-2);
}

.mobile-nav a.active {
  color: var(--color-accent);
  background: var(--color-paper-2);
}

.mobile-nav svg {
  width: 22px;
  height: 22px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.5;
  stroke-linecap: round;
  stroke-linejoin: round;
}

@media (min-width: 33rem) {
  body {
    background: var(--color-paper-2);
  }

  .mobile-frame {
    border-inline: 1px solid var(--color-rule);
  }
}

@media (pointer: coarse) {
  .mobile-nav a {
    min-height: 56px;
  }
}
</style>
