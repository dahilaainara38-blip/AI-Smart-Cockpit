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
        <a class="brand" href="/cockpit" aria-label="AI 智能座舱首页">
          <span class="brand-mark">AI</span>
          <span>智能座舱</span>
        </a>
        <div class="header-meta">
          <span>车辆控制</span>
          <RouterLink class="mobile-link" to="/mobile">
            手机端
          </RouterLink>
          <button
            class="refresh-button"
            type="button"
            :disabled="loading"
            @click="store.refresh"
          >
            {{ loading ? "刷新中" : "刷新状态" }}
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
  min-height: 100dvh;
  display: grid;
  place-items: center;
  padding: var(--space-lg);
}

.cockpit-shell {
  width: 100%;
  max-width: var(--container);
  height: min(calc(100dvh - var(--space-2xl)), 64rem);
  min-height: 0;
  display: grid;
  grid-template-rows: 68px minmax(0, 1fr) auto;
  border: 1px solid var(--line);
  border-radius: 16px;
  background: var(--color-paper);
  overflow: clip;
}

.cockpit-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: var(--space-md);
  padding-inline: var(--space-lg);
  border-bottom: 1px solid var(--line);
}

.brand {
  display: flex;
  align-items: center;
  gap: var(--space-sm);
  color: var(--text-primary);
  font-size: var(--text-sm);
  font-weight: 500;
  text-decoration: none;
  white-space: nowrap;
}

.brand-mark {
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  border: 1px solid var(--copper);
  border-radius: 50%;
  color: var(--copper);
  font-family: var(--font-display);
  font-size: var(--text-md);
}

.header-meta {
  display: flex;
  align-items: center;
  gap: var(--space-lg);
  color: var(--text-muted);
  font-size: var(--text-sm);
}

.refresh-button {
  min-width: 88px;
  min-height: var(--control-height);
  border: 1px solid var(--line-bright);
  border-radius: var(--radius-pill);
  background: transparent;
  color: var(--text-secondary);
  font-size: var(--text-sm);
  white-space: nowrap;
}

.mobile-link {
  color: var(--text-secondary);
  text-decoration: none;
  white-space: nowrap;
}

.mobile-link:hover {
  color: var(--color-accent);
}

.refresh-button:hover:not(:disabled) {
  border-color: var(--line-bright);
  background: var(--color-paper-2);
  color: var(--text-primary);
}

.refresh-button:disabled {
  opacity: 0.55;
}

.cockpit-grid {
  min-height: 0;
  display: grid;
  grid-template-columns:
    minmax(240px, 0.78fr)
    minmax(420px, 1.42fr)
    minmax(340px, 1.08fr);
  gap: var(--space-md);
  padding: var(--space-md);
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
    min-height: calc(100dvh - var(--space-2xl));
  }

  .cockpit-grid {
    grid-template-columns: minmax(0, 0.8fr) minmax(0, 1.2fr);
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
    padding-inline: var(--space-md);
  }

  .header-meta > span {
    display: none;
  }
}
</style>
