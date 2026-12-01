<script setup lang="ts">
import { onBeforeUnmount, onMounted } from "vue";
import { RouterLink } from "vue-router";
import { storeToRefs } from "pinia";
import AssistantStage from "../components/AssistantStage.vue";
import ClimateControl from "../components/ClimateControl.vue";
import SystemBar from "../components/SystemBar.vue";
import VehicleTelemetry from "../components/VehicleTelemetry.vue";
import { useVehicleStore } from "../stores/vehicle";

const store = useVehicleStore();
const { state, stateVersion, loading } = storeToRefs(store);

onMounted(() => {
  store.connectRealtime();
  void store.refresh();
});

onBeforeUnmount(() => {
  store.disconnectRealtime();
});
</script>

<template>
  <main class="cockpit-page">
    <section class="cockpit-shell">
      <header class="cockpit-header">
        <a class="brand" href="/cockpit" aria-label="AI Smart Cockpit 首页">
          <span class="brand-mark">AI</span>
          <span>SMART COCKPIT</span>
        </a>
        <div class="header-meta">
          <span>REMOTE VEHICLE INTERFACE</span>
          <RouterLink class="mobile-link" to="/mobile">
            MOBILE VIEW ↗
          </RouterLink>
          <button
            class="refresh-button"
            type="button"
            :disabled="loading"
            @click="store.refresh"
          >
            {{ loading ? "同步中" : "同步状态" }}
          </button>
        </div>
      </header>

      <div class="cockpit-grid">
        <VehicleTelemetry
          :vehicle="state"
          :state-version="stateVersion"
          :loading="loading"
        />
        <AssistantStage />
        <ClimateControl />
      </div>

      <SystemBar />
    </section>
  </main>
</template>

<style scoped lang="scss">
.cockpit-page {
  height: 100dvh;
  min-height: 100dvh;
  display: grid;
  place-items: center;
  padding: 24px;
  overflow: hidden;
}

.cockpit-shell {
  width: min(calc(100vw - 48px), calc((100dvh - 48px) * 16 / 9));
  height: min(calc(100dvh - 48px), calc((100vw - 48px) * 9 / 16));
  min-height: 0;
  display: grid;
  grid-template-rows: 66px minmax(0, 1fr) auto;
  border: 1px solid var(--line);
  border-radius: 32px;
  background:
    linear-gradient(120deg, rgb(255 255 255 / 2%), transparent 24%),
    rgb(5 19 22 / 88%);
  box-shadow:
    0 38px 100px rgb(0 0 0 / 48%),
    inset 0 0 80px rgb(112 190 183 / 3%);
  overflow: hidden;
}

.cockpit-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 0 clamp(20px, 2.6vw, 38px);
  border-bottom: 1px solid var(--line);
}

.brand {
  display: flex;
  align-items: center;
  gap: 11px;
  color: var(--text-primary);
  font-family: var(--font-data);
  font-size: 0.68rem;
  letter-spacing: 0.16em;
  text-decoration: none;
}

.brand-mark {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border: 1px solid var(--copper);
  border-radius: 50%;
  color: var(--copper);
  font-family: var(--font-display);
  font-size: 0.85rem;
  letter-spacing: 0;
}

.header-meta {
  display: flex;
  align-items: center;
  gap: clamp(18px, 3vw, 40px);
  color: var(--text-muted);
  font-family: var(--font-data);
  font-size: 0.61rem;
  letter-spacing: 0.11em;
}

.refresh-button {
  min-width: 92px;
  min-height: 32px;
  border: 1px solid var(--line-bright);
  border-radius: 999px;
  background: transparent;
  color: var(--text-secondary);
  font-family: inherit;
  font-size: 0.66rem;
  cursor: pointer;
}

.mobile-link {
  color: var(--copper);
  text-decoration: none;
}

.mobile-link:hover {
  color: var(--text-primary);
}

.refresh-button:hover:not(:disabled) {
  border-color: var(--ice);
  color: var(--text-primary);
}

.refresh-button:disabled {
  cursor: wait;
  opacity: 0.5;
}

.cockpit-grid {
  min-height: 0;
  display: grid;
  grid-template-columns: minmax(280px, 0.9fr) minmax(360px, 1.45fr) minmax(300px, 1.05fr);
  gap: 0;
}

@media (max-width: 1100px) {
  .cockpit-page {
    height: auto;
    min-height: 100dvh;
    overflow: visible;
  }

  .cockpit-shell {
    width: 100%;
    height: auto;
    min-height: calc(100dvh - 48px);
  }

  .cockpit-grid {
    grid-template-columns: minmax(260px, 0.85fr) minmax(340px, 1.15fr);
  }

  .cockpit-grid > :last-child {
    grid-column: 1 / -1;
    min-height: 470px;
  }
}

@media (max-width: 900px) {
  .cockpit-page {
    display: block;
    min-height: 100dvh;
    padding: 0;
  }

  .cockpit-shell {
    width: 100%;
    min-height: 100dvh;
    border: 0;
    border-radius: 0;
  }

  .cockpit-grid {
    display: flex;
    flex-direction: column;
  }

  .cockpit-header {
    padding: 0 20px;
  }

  .header-meta > span {
    display: none;
  }
}
</style>
