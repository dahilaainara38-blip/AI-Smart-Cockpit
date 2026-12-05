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
        <h1>AI 记忆</h1>
        <p>只保存明确、可验证的长期偏好。</p>
      </div>
      <button type="button" :disabled="loading" @click="load">
        {{ loading ? "同步中" : "刷新" }}
      </button>
    </header>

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
        <h2>待确认记忆</h2>
        <span>{{ pending.length }} 项</span>
      </div>
      <article
        v-for="candidate in pending"
        :key="candidate.id"
        class="candidate-card"
      >
        <small>{{ LABELS[candidate.memoryKey] }}</small>
        <strong>{{ candidate.displayValue }}</strong>
        <p>来源：推断偏好，置信度 {{ Math.round(candidate.confidence * 100) }}%</p>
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
        <h2>正在使用</h2>
        <span>{{ memories.length }} 项</span>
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
          <b>{{ memory.source === "EXPLICIT" ? "明确保存" : "推断保存" }}</b>
        </div>

        <div v-if="editingId === memory.id" class="memory-editor">
          <input
            v-model.number="editNumber"
            type="range"
            min="0"
            max="30"
            step="1"
          />
          <span class="figure">{{ editNumber }}</span>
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
  gap: var(--space-lg);
  padding: var(--space-sm) var(--space-md) var(--space-xl);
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
  gap: var(--space-sm);
}

.memory-heading h1 {
  font-family: var(--font-display);
  font-size: var(--text-display-s);
  font-weight: 400;
  line-height: 1;
}

.memory-heading p {
  margin-top: var(--space-xs);
  color: var(--color-muted);
  font-size: var(--text-sm);
  line-height: 1.5;
}

.memory-heading button,
.memory-actions button,
.candidate-card button,
.memory-editor button {
  min-height: var(--hit-target);
  padding-inline: var(--space-md);
  border: 1px solid var(--color-rule-2);
  border-radius: var(--radius-pill);
  background: transparent;
  color: var(--color-ink-2);
  font-size: var(--text-sm);
  white-space: nowrap;
}

.memory-heading button:hover:not(:disabled),
.memory-actions button:hover,
.candidate-card button:hover,
.memory-editor button:hover {
  background: var(--color-paper-3);
  color: var(--color-ink);
}

.memory-heading button:disabled {
  border-color: var(--color-rule);
  background: var(--color-paper-2);
  color: var(--color-muted);
  cursor: not-allowed;
  opacity: 0.55;
}

.memory-settings {
  padding: var(--space-md);
  border-radius: var(--radius-card);
  background: var(--color-paper-2);
}

.memory-settings > div {
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
}

.memory-settings > div span {
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.memory-settings label {
  display: flex;
  min-width: var(--hit-target);
  min-height: var(--hit-target);
  flex-direction: column;
  gap: var(--space-xs);
  align-items: center;
  justify-content: center;
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.memory-settings input {
  width: 20px;
  height: 20px;
  accent-color: var(--color-accent);
}

.memory-section {
  display: flex;
  flex-direction: column;
  gap: var(--space-sm);
}

.section-heading h2 {
  font-family: var(--font-body);
  font-size: var(--text-lg);
  font-weight: 500;
}

.section-heading span {
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.memory-card,
.candidate-card {
  display: flex;
  flex-direction: column;
  gap: var(--space-sm);
  padding: var(--space-md);
  border-radius: var(--radius-card);
  background: var(--color-paper-2);
}

.memory-card-heading > div {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: var(--space-xs);
}

.memory-card small,
.candidate-card small {
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.memory-card strong,
.candidate-card strong {
  font-size: var(--text-md);
  font-weight: 500;
}

.memory-card b {
  color: var(--color-live);
  font-size: var(--text-xs);
  font-weight: 400;
  white-space: nowrap;
}

.candidate-card {
  background: var(--warning-surface);
}

.candidate-card p {
  color: var(--color-muted);
  font-size: var(--text-xs);
}

.candidate-card > div {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-xs);
}

.candidate-card > div button:last-child,
.memory-actions button:not(.danger) {
  border-color: var(--color-accent);
  color: var(--color-accent);
}

.memory-actions button.danger {
  border-color: var(--color-error);
  color: var(--color-error);
}

.memory-editor {
  align-items: stretch;
}

.memory-editor input {
  min-width: 0;
  flex: 1;
  min-height: var(--hit-target);
  accent-color: var(--color-accent);
}

.memory-editor span {
  min-width: 2ch;
  align-self: center;
  color: var(--color-ink);
  font-family: var(--font-outlier);
  font-size: var(--text-sm);
}

.empty-memory,
.memory-error {
  padding: var(--space-md);
  border-radius: var(--radius-card);
  color: var(--color-muted);
  background: var(--color-paper-2);
  font-size: var(--text-sm);
  line-height: 1.6;
}

.memory-error {
  color: var(--color-error);
}
</style>
