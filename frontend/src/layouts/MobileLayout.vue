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
  return realtimeConnected.value ? "车辆实时在线" : "正在恢复连接";
});

const commandLabel = computed(() => {
  if (!lastCommand.value) {
    return "等待远程操作";
  }
  return lastCommand.value.status === "SUCCEEDED"
    ? `指令完成 · ${lastCommand.value.commandType.replaceAll("_", " ")}`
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
          <strong>SMART COCKPIT</strong>
          <small>REMOTE KEY / CAR-001</small>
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
      <span class="live-dot"></span>
      <strong>{{ connectionLabel }}</strong>
      <span>状态 {{ stateVersion.toString().padStart(2, "0") }}</span>
    </div>

    <main class="mobile-content">
      <RouterView />
    </main>

    <div class="command-receipt" aria-live="polite">
      <span>{{ commandPending ? "BUSY" : "LAST" }}</span>
      <strong>{{ commandLabel }}</strong>
      <span v-if="state?.parkingState === 'PARKED'">P</span>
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
  --mobile-bg: #071113;
  --mobile-surface: #101d1f;
  --mobile-raised: #162629;
  --mobile-ink: #eef5f0;
  --mobile-muted: #829b97;
  --mobile-line: rgb(171 218 209 / 13%);
  --mobile-mint: #8ee0c1;
  --mobile-copper: #e7a06a;
  --mobile-danger: #ff8878;
  position: relative;
  width: min(100%, 520px);
  height: 100dvh;
  min-height: 100dvh;
  margin: 0 auto;
  display: grid;
  grid-template-rows: auto auto minmax(0, 1fr) auto auto auto;
  overflow: hidden;
  color: var(--mobile-ink);
  background:
    radial-gradient(circle at 84% 8%, rgb(74 144 226 / 11%), transparent 27%),
    radial-gradient(circle at 8% 40%, rgb(131 199 193 / 9%), transparent 35%),
    var(--mobile-bg);
  box-shadow: 0 0 90px rgb(0 0 0 / 55%);
}

.mobile-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: calc(18px + env(safe-area-inset-top)) 20px 12px;
}

.mobile-brand {
  display: flex;
  gap: 11px;
  align-items: center;
  color: inherit;
  text-decoration: none;
}

.brand-symbol {
  display: grid;
  width: 38px;
  height: 38px;
  place-items: center;
  border: 1px solid var(--mobile-copper);
  border-radius: 50%;
  color: var(--mobile-copper);
  font-family: var(--font-display);
  font-size: 0.9rem;
}

.mobile-brand > span:last-child {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.mobile-brand strong,
.mobile-brand small,
.live-strip,
.command-receipt,
.mobile-nav {
  font-family: var(--font-data);
}

.mobile-brand strong {
  font-size: 0.68rem;
  letter-spacing: 0.12em;
}

.mobile-brand small {
  color: var(--mobile-muted);
  font-size: 0.53rem;
  letter-spacing: 0.09em;
}

.sync-button {
  display: grid;
  width: 40px;
  height: 40px;
  place-items: center;
  border: 1px solid var(--mobile-line);
  border-radius: 50%;
  background: rgb(255 255 255 / 3%);
  color: var(--mobile-muted);
  cursor: pointer;
}

.sync-button:disabled {
  opacity: 0.45;
}

.sync-button svg {
  width: 17px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.5;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.live-strip {
  display: flex;
  gap: 8px;
  align-items: center;
  padding: 0 22px 12px;
  color: var(--mobile-muted);
  font-size: 0.57rem;
  letter-spacing: 0.08em;
}

.live-strip strong {
  color: var(--mobile-copper);
  font-weight: 500;
}

.live-strip.connected strong {
  color: var(--mobile-mint);
}

.live-strip > span:last-child {
  margin-left: auto;
}

.live-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--mobile-copper);
  box-shadow: 0 0 0 4px rgb(231 160 106 / 10%);
}

.connected .live-dot {
  background: var(--mobile-mint);
  box-shadow: 0 0 0 4px rgb(142 224 193 / 10%);
}

.mobile-content {
  min-height: 0;
  overflow-y: auto;
  overscroll-behavior-y: contain;
  scrollbar-width: none;
}

.mobile-content::-webkit-scrollbar {
  display: none;
}

.command-receipt {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  gap: 10px;
  align-items: center;
  min-height: 35px;
  padding: 0 20px;
  border-top: 1px solid var(--mobile-line);
  border-bottom: 1px solid var(--mobile-line);
  color: var(--mobile-muted);
  font-size: 0.52rem;
  letter-spacing: 0.08em;
}

.command-receipt strong {
  overflow: hidden;
  color: #a8bdb8;
  font-weight: 500;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.command-receipt > span:first-child {
  color: var(--mobile-copper);
}

.global-error {
  margin: 0;
  padding: 8px 20px;
  color: var(--mobile-danger);
  background: rgb(255 136 120 / 9%);
  font-size: 0.72rem;
}

.mobile-nav {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 4px;
  padding: 7px 14px calc(8px + env(safe-area-inset-bottom));
  border-top: 1px solid var(--mobile-line);
  background: rgb(7 17 19 / 94%);
  backdrop-filter: blur(18px);
}

.mobile-nav a {
  display: flex;
  min-height: 49px;
  flex-direction: column;
  gap: 4px;
  align-items: center;
  justify-content: center;
  border-radius: 14px;
  color: var(--mobile-muted);
  font-size: 0.56rem;
  letter-spacing: 0.08em;
  text-decoration: none;
}

.mobile-nav a.active {
  color: var(--mobile-mint);
  background: rgb(142 224 193 / 7%);
}

.mobile-nav svg {
  width: 19px;
  height: 19px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.4;
  stroke-linecap: round;
  stroke-linejoin: round;
}

@media (min-width: 521px) {
  body {
    background: #03090a;
  }

  .mobile-frame {
    border-inline: 1px solid var(--mobile-line);
  }
}
</style>
