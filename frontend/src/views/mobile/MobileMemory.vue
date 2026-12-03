<script setup lang="ts">
import { onMounted, ref } from "vue";
import {
  confirmMemoryCandidate,
  deleteMemory,
  fetchMemories,
  fetchMemorySettings,
  fetchPendingMemories,
  rejectMemoryCandidate,
  saveMemorySettings,
  updateMemory,
  type MemoryCandidate,
  type MemoryItem,
  type MemorySettings,
  type MemoryValue,
} from "../../api/memory";

const memories = ref<MemoryItem[]>([]);
const pending = ref<MemoryCandidate[]>([]);
const settings = ref<MemorySettings>({
  extractionEnabled: true,
  retrievalEnabled: true,
});
const loading = ref(false);
const error = ref("");
const editingId = ref("");
const editNumber = ref(24);

const LABELS: Record<MemoryItem["memoryKey"], string> = {
  default_ac_temperature: "默认空调温度",
  preferred_seat_ventilation: "座椅通风偏好",
  assistant_response_style: "回答风格",
};

onMounted(load);

async function load() {
  loading.value = true;
  error.value = "";
  try {
    const [activeItems, candidates, currentSettings] = await Promise.all([
      fetchMemories(),
      fetchPendingMemories(),
      fetchMemorySettings(),
    ]);
    memories.value = activeItems;
    pending.value = candidates;
    settings.value = currentSettings;
  } catch (requestError) {
    error.value = readError(requestError);
  } finally {
    loading.value = false;
  }
}

async function confirmCandidate(id: string) {
  await run(async () => {
    await confirmMemoryCandidate(id);
    await load();
  });
}

async function rejectCandidate(id: string) {
  await run(async () => {
    await rejectMemoryCandidate(id);
    await load();
  });
}

function startEdit(memory: MemoryItem) {
  editingId.value = memory.id;
  editNumber.value =
    memory.value.temperature ?? memory.value.level ?? 24;
}

async function saveEdit(memory: MemoryItem) {
  let value: MemoryValue;
  if (memory.memoryKey === "default_ac_temperature") {
    value = { temperature: editNumber.value, unit: "C" };
  } else if (memory.memoryKey === "preferred_seat_ventilation") {
    value = { enabled: editNumber.value > 0, level: editNumber.value };
  } else {
    value = { style: editNumber.value > 0 ? "DETAILED" : "BRIEF" };
  }
  await run(async () => {
    await updateMemory(memory.id, value);
    editingId.value = "";
    await load();
  });
}

async function toggleStyle(memory: MemoryItem) {
  await run(async () => {
    await updateMemory(memory.id, {
      style: memory.value.style === "BRIEF" ? "DETAILED" : "BRIEF",
    });
    await load();
  });
}

async function removeMemory(id: string) {
  await run(async () => {
    await deleteMemory(id);
    await load();
  });
}

async function updateSettings() {
  await run(async () => {
    settings.value = await saveMemorySettings(settings.value);
  });
}

async function run(action: () => Promise<void>) {
  loading.value = true;
  error.value = "";
  try {
    await action();
  } catch (requestError) {
    error.value = readError(requestError);
  } finally {
    loading.value = false;
  }
}

function readError(errorValue: unknown): string {
  if (
    typeof errorValue === "object" &&
    errorValue !== null &&
    "response" in errorValue
  ) {
    const response = (errorValue as {
      response?: { data?: { message?: string } };
    }).response;
    if (response?.data?.message) {
      return response.data.message;
    }
  }
  return "记忆服务暂时不可用";
}
</script>

<template>
  <div class="mobile-memory">
    <header class="memory-heading">
      <div>
        <span>MEMORY CONTROL</span>
        <h1>AI 记忆</h1>
      </div>
      <button type="button" :disabled="loading" @click="load">
        {{ loading ? "同步中" : "刷新" }}
      </button>
    </header>

    <p class="memory-intro">
      只保存明确、可验证的长期偏好。临时车控不会成为长期记忆。
    </p>

    <section class="memory-settings">
      <div>
        <strong>长期记忆</strong>
        <span>关闭后仍保留近期会话上下文</span>
      </div>
      <label>
        <span>读取</span>
        <input
          v-model="settings.retrievalEnabled"
          type="checkbox"
          @change="updateSettings"
        />
      </label>
      <label>
        <span>提取</span>
        <input
          v-model="settings.extractionEnabled"
          type="checkbox"
          @change="updateSettings"
        />
      </label>
    </section>

    <section v-if="pending.length" class="memory-section">
      <div class="section-heading">
        <span>WAITING FOR YOU</span>
        <strong>待确认记忆</strong>
      </div>
      <article
        v-for="candidate in pending"
        :key="candidate.id"
        class="candidate-card"
      >
        <small>{{ LABELS[candidate.memoryKey] }}</small>
        <strong>{{ candidate.displayValue }}</strong>
        <p>来源：推断偏好 · 置信度 {{ Math.round(candidate.confidence * 100) }}%</p>
        <div>
          <button type="button" @click="rejectCandidate(candidate.id)">
            拒绝
          </button>
          <button type="button" @click="confirmCandidate(candidate.id)">
            确认记住
          </button>
        </div>
      </article>
    </section>

    <section class="memory-section">
      <div class="section-heading">
        <span>ACTIVE MEMORIES</span>
        <strong>正在使用</strong>
      </div>
      <p v-if="!memories.length" class="empty-memory">
        还没有长期偏好。可以说“以后默认24度”或“我喜欢简洁回答”。
      </p>
      <article
        v-for="memory in memories"
        :key="memory.id"
        class="memory-card"
      >
        <div class="memory-card-heading">
          <div>
            <small>{{ LABELS[memory.memoryKey] }}</small>
            <strong>{{ memory.displayValue }}</strong>
          </div>
          <b>{{ memory.source }}</b>
        </div>

        <div v-if="editingId === memory.id" class="memory-editor">
          <input
            v-model.number="editNumber"
            type="range"
            min="0"
            max="30"
            step="1"
          />
          <span>{{ editNumber }}</span>
          <button type="button" @click="saveEdit(memory)">保存</button>
        </div>

        <div class="memory-actions">
          <button
            v-if="memory.memoryKey === 'assistant_response_style'"
            type="button"
            @click="toggleStyle(memory)"
          >
            切换风格
          </button>
          <button v-else type="button" @click="startEdit(memory)">
            修改
          </button>
          <button type="button" class="danger" @click="removeMemory(memory.id)">
            删除
          </button>
        </div>
      </article>
    </section>

    <p v-if="error" class="memory-error" role="alert">{{ error }}</p>
  </div>
</template>

<style scoped lang="scss">
.mobile-memory {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 10px 20px 28px;
}

.memory-heading,
.memory-settings,
.section-heading,
.memory-card-heading,
.memory-actions,
.memory-editor {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.memory-heading span,
.memory-settings span,
.section-heading span,
.memory-card small,
.memory-card b,
.candidate-card small,
.candidate-card p,
.memory-intro,
.memory-error {
  font-family: var(--font-data);
}

.memory-heading span,
.section-heading span {
  color: var(--mobile-muted);
  font-size: 0.53rem;
  letter-spacing: 0.1em;
}

.memory-heading h1 {
  margin: 6px 0 0;
  font-family: var(--font-display);
  font-size: clamp(2.45rem, 12vw, 4rem);
  font-weight: 400;
  letter-spacing: -0.06em;
}

.memory-heading button,
.memory-actions button,
.candidate-card button,
.memory-editor button {
  min-height: 36px;
  padding: 0 13px;
  border: 1px solid var(--mobile-line);
  border-radius: 12px;
  background: transparent;
  color: var(--mobile-muted);
  font: inherit;
  font-size: 0.65rem;
}

.memory-intro {
  margin: 0;
  color: var(--mobile-muted);
  font-size: 0.61rem;
  line-height: 1.7;
}

.memory-settings {
  padding: 15px;
  border: 1px solid var(--mobile-line);
  border-radius: 18px;
  background: var(--mobile-surface);
}

.memory-settings > div {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.memory-settings > div span {
  color: var(--mobile-muted);
  font-size: 0.51rem;
}

.memory-settings label {
  display: flex;
  flex-direction: column;
  gap: 4px;
  align-items: center;
}

.memory-settings label span {
  color: var(--mobile-muted);
  font-size: 0.5rem;
}

.memory-settings input {
  width: 38px;
  accent-color: var(--mobile-mint);
}

.memory-section {
  display: flex;
  flex-direction: column;
  gap: 9px;
}

.section-heading strong {
  display: block;
  margin-top: 4px;
  font-size: 0.86rem;
  font-weight: 500;
}

.memory-card,
.candidate-card {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 15px;
  border: 1px solid var(--mobile-line);
  border-radius: 18px;
  background: var(--mobile-surface);
}

.memory-card-heading > div {
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.memory-card small,
.candidate-card small {
  color: var(--mobile-muted);
  font-size: 0.52rem;
}

.memory-card strong,
.candidate-card strong {
  font-size: 0.9rem;
  font-weight: 500;
}

.memory-card b {
  color: var(--mobile-mint);
  font-size: 0.48rem;
  font-weight: 500;
}

.candidate-card {
  border-color: rgb(231 160 106 / 28%);
  background: rgb(85 53 34 / 18%);
}

.candidate-card p {
  margin: 0;
  color: var(--mobile-muted);
  font-size: 0.54rem;
}

.candidate-card > div {
  display: grid;
  grid-template-columns: 1fr 1.4fr;
  gap: 8px;
}

.candidate-card button:last-child {
  border-color: rgb(142 224 193 / 28%);
  color: var(--mobile-mint);
}

.memory-actions {
  justify-content: flex-end;
  padding-top: 9px;
  border-top: 1px solid var(--mobile-line);
}

.memory-actions .danger {
  color: var(--mobile-danger);
}

.memory-editor {
  padding: 9px 0;
}

.memory-editor input {
  flex: 1;
  accent-color: var(--mobile-copper);
}

.memory-editor span {
  color: var(--mobile-copper);
  font-family: var(--font-data);
  font-size: 0.7rem;
}

.empty-memory {
  margin: 0;
  padding: 22px 16px;
  border: 1px dashed var(--mobile-line);
  border-radius: 16px;
  color: var(--mobile-muted);
  font-size: 0.65rem;
  line-height: 1.7;
  text-align: center;
}

.memory-error {
  margin: 0;
  color: var(--mobile-danger);
  font-size: 0.61rem;
}
</style>
