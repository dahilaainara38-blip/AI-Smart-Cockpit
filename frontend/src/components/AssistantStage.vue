<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from "vue";

const now = ref(new Date());
let timer: number | undefined;

const time = computed(() =>
  new Intl.DateTimeFormat("zh-CN", {
    hour: "2-digit",
    minute: "2-digit",
    hour12: false,
  }).format(now.value),
);

onMounted(() => {
  timer = window.setInterval(() => {
    now.value = new Date();
  }, 30_000);
});

onBeforeUnmount(() => {
  if (timer) {
    window.clearInterval(timer);
  }
});
</script>

<template>
  <section class="assistant-stage" aria-label="AI 助手区域">
    <div class="stage-grid" aria-hidden="true"></div>
    <div class="stage-copy">
      <p class="stage-kicker">CABIN INTELLIGENCE / PHASE 01</p>
      <h2>座舱已就绪</h2>
      <p class="stage-description">
        车辆数据与空调控制已连接。下一阶段接入自然语言与语音交互。
      </p>
    </div>

    <div class="assistant-presence" aria-hidden="true">
      <div class="presence-ring ring-one"></div>
      <div class="presence-ring ring-two"></div>
      <div class="presence-core">
        <span>AI</span>
      </div>
      <div class="waveform">
        <i
          v-for="bar in 13"
          :key="bar"
          :style="{
            height: `${4 + (bar % 5) * 3}px`,
            opacity: 0.18 + (bar % 4) * 0.07,
          }"
        ></i>
      </div>
    </div>

    <div class="stage-footer">
      <span>ASSISTANT CHANNEL / STANDBY</span>
      <span class="clock">{{ time }}</span>
    </div>
  </section>
</template>

<style scoped lang="scss">
.assistant-stage {
  position: relative;
  min-height: 0;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: clamp(24px, 3vw, 44px);
  border-top: 1px solid var(--line);
  border-bottom: 1px solid var(--line);
  background:
    radial-gradient(circle at 50% 55%, rgb(91 167 163 / 12%), transparent 34%),
    linear-gradient(180deg, rgb(255 255 255 / 2%), transparent 65%);
  overflow: hidden;
}

.stage-grid {
  position: absolute;
  inset: 0;
  opacity: 0.23;
  background-image:
    linear-gradient(rgb(148 205 199 / 9%) 1px, transparent 1px),
    linear-gradient(90deg, rgb(148 205 199 / 9%) 1px, transparent 1px);
  background-size: 54px 54px;
  mask-image: linear-gradient(to bottom, transparent, #000 25%, transparent 90%);
}

.stage-copy,
.stage-footer,
.assistant-presence {
  position: relative;
  z-index: 1;
}

.stage-kicker,
.stage-footer {
  color: var(--text-muted);
  font-family: var(--font-data);
  font-size: 0.63rem;
  letter-spacing: 0.13em;
}

.stage-kicker {
  margin: 0 0 16px;
}

h2 {
  margin: 0;
  font-family: var(--font-display);
  font-size: clamp(2.5rem, 4.7vw, 5.5rem);
  font-weight: 400;
  letter-spacing: -0.06em;
  line-height: 0.98;
}

.stage-description {
  max-width: 34ch;
  margin: 18px 0 0;
  color: var(--text-secondary);
  font-size: clamp(0.77rem, 1vw, 0.95rem);
  line-height: 1.8;
}

.assistant-presence {
  align-self: center;
  display: grid;
  place-items: center;
  width: clamp(150px, 18vw, 240px);
  aspect-ratio: 1;
}

.presence-ring {
  position: absolute;
  border-radius: 50%;
}

.ring-one {
  inset: 0;
  border: 1px solid rgb(117 197 190 / 24%);
  background:
    radial-gradient(circle, transparent 57%, rgb(111 194 187 / 8%) 58%, transparent 60%),
    conic-gradient(from 40deg, transparent, rgb(110 194 186 / 28%), transparent 40%);
  animation: drift 18s linear infinite;
}

.ring-two {
  inset: 13%;
  border: 1px dashed rgb(222 157 103 / 32%);
  animation: drift 24s linear infinite reverse;
}

.presence-core {
  display: grid;
  place-items: center;
  width: 44%;
  aspect-ratio: 1;
  border: 1px solid rgb(146 211 204 / 22%);
  border-radius: 50%;
  background: rgb(8 28 31 / 72%);
  box-shadow: 0 0 44px rgb(100 182 176 / 11%);
}

.presence-core span {
  color: var(--ice);
  font-family: var(--font-display);
  font-size: clamp(1.4rem, 2.1vw, 2.5rem);
  letter-spacing: 0.02em;
}

.waveform {
  position: absolute;
  bottom: -13px;
  display: flex;
  align-items: center;
  gap: 3px;
  height: 26px;
}

.waveform i {
  width: 2px;
  border-radius: 2px;
  background: var(--ice);
}

.stage-footer {
  display: flex;
  justify-content: space-between;
}

.clock {
  color: var(--text-primary);
  font-size: 0.76rem;
}

@keyframes drift {
  to {
    transform: rotate(360deg);
  }
}

@media (max-width: 900px) {
  .assistant-stage {
    min-height: 410px;
    padding: 28px 24px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .presence-ring {
    animation: none;
  }
}
</style>
