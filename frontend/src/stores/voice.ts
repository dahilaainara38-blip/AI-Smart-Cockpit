import { computed, ref } from "vue";
import { defineStore } from "pinia";
import { synthesizeSpeech } from "../api/speech";
import {
  connectRealtimeSpeech,
  type RealtimeSpeechConnection,
} from "../api/realtimeSpeech";

const TARGET_SAMPLE_RATE = 16_000;
const MAX_BUFFERED_AUDIO_BYTES = 1_000_000;

export interface CompletedUtterance {
  id: number;
  text: string;
}

export const useVoiceStore = defineStore("voice", () => {
  const recording = ref(false);
  const transcribing = ref(false);
  const speaking = ref(false);
  const elapsedSeconds = ref(0);
  const error = ref("");
  const lastTranscript = ref("");
  const partialTranscript = ref("");
  const completedUtterance = ref<CompletedUtterance | null>(null);
  const transcriptionProvider = ref("");
  const synthesisProvider = ref("");

  let microphoneStream: MediaStream | null = null;
  let audioContext: AudioContext | null = null;
  let audioSource: MediaStreamAudioSourceNode | null = null;
  let audioProcessor: ScriptProcessorNode | null = null;
  let silentGain: GainNode | null = null;
  let recordingTimer: number | undefined;
  let activeAudio: HTMLAudioElement | null = null;
  let realtimeConnection: RealtimeSpeechConnection | null = null;
  let realtimeReady = false;
  let utteranceFinished = false;
  let completionSequence = 0;
  let pendingAudio = new Uint8Array();

  const recordingSupported = computed(() =>
    typeof window !== "undefined" &&
    ("AudioContext" in window || "webkitAudioContext" in window) &&
    Boolean(navigator.mediaDevices?.getUserMedia),
  );

  async function startRecording() {
    if (recording.value) {
      return true;
    }
    if (!recordingSupported.value) {
      error.value = "当前浏览器不支持录音，请使用最新版 Chrome、Edge 或 Safari";
      return false;
    }

    cancelSpeech();
    error.value = "";
    lastTranscript.value = "";
    partialTranscript.value = "";
    try {
      microphoneStream = await navigator.mediaDevices.getUserMedia({
        audio: true,
      });
      realtimeReady = false;
      utteranceFinished = false;
      pendingAudio = new Uint8Array();
      realtimeConnection = connectRealtimeSpeech({
        onReady() {
          realtimeReady = true;
          flushPendingAudio();
        },
        onPartial(text) {
          partialTranscript.value = text;
          lastTranscript.value = text;
        },
        onSentence(text) {
          if (text) {
            partialTranscript.value = text;
            lastTranscript.value = text;
            finishUtterance();
          }
        },
        onCompleted(text) {
          completeUtterance(text || lastTranscript.value);
        },
        onError(message) {
          failRealtime(message);
        },
        onUnexpectedClose() {
          if (!utteranceFinished) {
            failRealtime("实时语音连接已断开");
          }
        },
      });
      const AudioContextConstructor =
        window.AudioContext ??
        (window as typeof window & {
          webkitAudioContext?: typeof AudioContext;
        }).webkitAudioContext;
      if (!AudioContextConstructor) {
        throw new Error("AudioContext is not available");
      }
      audioContext = new AudioContextConstructor();
      await audioContext.resume();
      audioSource = audioContext.createMediaStreamSource(microphoneStream);
      audioProcessor = audioContext.createScriptProcessor(4096, 1, 1);
      silentGain = audioContext.createGain();
      silentGain.gain.value = 0;
      audioProcessor.onaudioprocess = (event) => {
        const pcm = encodePcm16(
          resampleChunk(
            event.inputBuffer.getChannelData(0),
            audioContext?.sampleRate ?? TARGET_SAMPLE_RATE,
          ),
        );
        if (realtimeReady) {
          realtimeConnection?.sendAudio(pcm);
        }
        else {
          appendPendingAudio(new Uint8Array(pcm));
        }
      };
      audioSource.connect(audioProcessor);
      audioProcessor.connect(silentGain);
      silentGain.connect(audioContext.destination);
      recording.value = true;
      elapsedSeconds.value = 0;
      recordingTimer = window.setInterval(() => {
        elapsedSeconds.value += 1;
      }, 1_000);
      return true;
    } catch {
      releaseMicrophone();
      error.value = "无法使用麦克风，请检查浏览器权限";
      return false;
    }
  }

  function stopRecording() {
    if (!recording.value) {
      return;
    }
    finishUtterance();
    transcribing.value = true;
  }

  async function speak(text: string) {
    const normalized = text.trim();
    if (!normalized) {
      return;
    }
    cancelSpeech();
    speaking.value = true;
    error.value = "";
    try {
      const response = await synthesizeSpeech(normalized);
      synthesisProvider.value = response.provider;
      const audioSource = response.audioBase64
        ? `data:${response.format};base64,${response.audioBase64}`
        : response.audioUrl;
      if (audioSource) {
        try {
          await playAudio(audioSource);
        } catch {
          playBrowserSpeech(normalized);
        }
      }
      else {
        playBrowserSpeech(normalized);
      }
    } catch (requestError) {
      if ("speechSynthesis" in window) {
        playBrowserSpeech(normalized);
      }
      else {
        speaking.value = false;
        error.value = readError(requestError, "语音播报失败");
      }
    }
  }

  function cancelRecording() {
    releaseMicrophone();
    realtimeConnection?.close();
    realtimeConnection = null;
    realtimeReady = false;
    utteranceFinished = false;
    pendingAudio = new Uint8Array();
    recording.value = false;
    transcribing.value = false;
  }

  function cancelSpeech() {
    activeAudio?.pause();
    activeAudio = null;
    if ("speechSynthesis" in window) {
      window.speechSynthesis.cancel();
    }
    speaking.value = false;
  }

  function releaseMicrophone() {
    if (recordingTimer) {
      window.clearInterval(recordingTimer);
      recordingTimer = undefined;
    }
    audioProcessor?.disconnect();
    audioProcessor = null;
    audioSource?.disconnect();
    audioSource = null;
    silentGain?.disconnect();
    silentGain = null;
    microphoneStream?.getTracks().forEach((track) => track.stop());
    microphoneStream = null;
    void audioContext?.close().catch(() => undefined);
    audioContext = null;
    recording.value = false;
  }

  function finishUtterance() {
    if (utteranceFinished) {
      return;
    }
    utteranceFinished = true;
    transcribing.value = true;
    releaseMicrophone();
    realtimeConnection?.stop();
  }

  function completeUtterance(text: string) {
    if (!text.trim()) {
      failRealtime("没有识别到语音，请重新录入");
      return;
    }
    transcriptionProvider.value = "ALIYUN_REALTIME";
    lastTranscript.value = text;
    partialTranscript.value = text;
    completedUtterance.value = {
      id: ++completionSequence,
      text,
    };
    transcribing.value = false;
    realtimeReady = false;
    pendingAudio = new Uint8Array();
    realtimeConnection?.close();
    realtimeConnection = null;
  }

  function failRealtime(message: string) {
    utteranceFinished = true;
    error.value = message;
    transcribing.value = false;
    realtimeReady = false;
    pendingAudio = new Uint8Array();
    releaseMicrophone();
    realtimeConnection?.close();
    realtimeConnection = null;
  }

  function appendPendingAudio(chunk: Uint8Array) {
    if (pendingAudio.length + chunk.length > MAX_BUFFERED_AUDIO_BYTES) {
      pendingAudio = new Uint8Array();
      return;
    }
    const merged = new Uint8Array(pendingAudio.length + chunk.length);
    merged.set(pendingAudio);
    merged.set(chunk, pendingAudio.length);
    pendingAudio = merged;
  }

  function flushPendingAudio() {
    if (!realtimeReady || pendingAudio.length === 0) {
      return;
    }
    const audio = pendingAudio.buffer.slice(
      pendingAudio.byteOffset,
      pendingAudio.byteOffset + pendingAudio.byteLength,
    );
    pendingAudio = new Uint8Array();
    realtimeConnection?.sendAudio(audio);
  }

  function playBrowserSpeech(text: string) {
    if (!("speechSynthesis" in window)) {
      speaking.value = false;
      error.value = "占位 TTS 未返回音频，当前浏览器也不支持本地播报";
      return;
    }
    speaking.value = true;
    const utterance = new SpeechSynthesisUtterance(text);
    utterance.lang = "zh-CN";
    utterance.rate = 1;
    utterance.pitch = 1;
    const chineseVoice = window.speechSynthesis
      .getVoices()
      .find((voice) => voice.lang.toLowerCase().startsWith("zh"));
    if (chineseVoice) {
      utterance.voice = chineseVoice;
    }
    utterance.onend = () => {
      speaking.value = false;
    };
    utterance.onerror = (event) => {
      speaking.value = false;
      if (event.error !== "canceled" && event.error !== "interrupted") {
        error.value = "浏览器本地播报失败";
      }
    };
    window.speechSynthesis.speak(utterance);
  }

  function playAudio(source: string): Promise<void> {
    return new Promise((resolve, reject) => {
      activeAudio = new Audio(source);
      activeAudio.addEventListener(
        "ended",
        () => {
          activeAudio = null;
          speaking.value = false;
          resolve();
        },
        { once: true },
      );
      activeAudio.addEventListener(
        "error",
        () => {
          activeAudio = null;
          speaking.value = false;
          reject(new Error("audio playback failed"));
        },
        { once: true },
      );
      void activeAudio.play().catch((playError: unknown) => {
        activeAudio = null;
        speaking.value = false;
        reject(playError);
      });
    });
  }

  return {
    recording,
    transcribing,
    speaking,
    elapsedSeconds,
    error,
    lastTranscript,
    partialTranscript,
    completedUtterance,
    transcriptionProvider,
    synthesisProvider,
    recordingSupported,
    startRecording,
    stopRecording,
    speak,
    cancelRecording,
    cancelSpeech,
  };
});

function readError(error: unknown, fallback: string): string {
  if (
    typeof error === "object" &&
    error !== null &&
    "response" in error
  ) {
    const response = (error as {
      response?: { data?: { message?: string; detail?: string } };
    }).response;
    if (response?.data?.message) {
      return response.data.message;
    }
    if (response?.data?.detail) {
      return response.data.detail;
    }
  }
  return fallback;
}

function resampleChunk(
  samples: Float32Array,
  sourceRate: number,
): Float32Array {
  if (sourceRate === TARGET_SAMPLE_RATE || samples.length === 0) {
    return samples;
  }
  const ratio = sourceRate / TARGET_SAMPLE_RATE;
  const outputLength = Math.max(1, Math.round(samples.length / ratio));
  const output = new Float32Array(outputLength);
  for (let index = 0; index < outputLength; index += 1) {
    const position = index * ratio;
    const lower = Math.floor(position);
    const upper = Math.min(lower + 1, samples.length - 1);
    const fraction = position - lower;
    output[index] =
      samples[lower] * (1 - fraction) + samples[upper] * fraction;
  }
  return output;
}

function encodePcm16(samples: Float32Array): ArrayBuffer {
  const buffer = new ArrayBuffer(samples.length * 2);
  const view = new DataView(buffer);
  let offset = 0;
  for (const sample of samples) {
    const value = Math.max(-1, Math.min(1, sample));
    view.setInt16(
      offset,
      value < 0 ? value * 0x8000 : value * 0x7fff,
      true,
    );
    offset += 2;
  }
  return buffer;
}
