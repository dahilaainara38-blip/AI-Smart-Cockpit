import { computed, ref } from "vue";
import { defineStore } from "pinia";
import {
  synthesizeSpeech,
  transcribeAudio,
} from "../api/speech";

const TARGET_SAMPLE_RATE = 16_000;

export const useVoiceStore = defineStore("voice", () => {
  const recording = ref(false);
  const transcribing = ref(false);
  const speaking = ref(false);
  const elapsedSeconds = ref(0);
  const error = ref("");
  const lastTranscript = ref("");
  const transcriptionProvider = ref("");
  const synthesisProvider = ref("");

  let microphoneStream: MediaStream | null = null;
  let audioContext: AudioContext | null = null;
  let audioSource: MediaStreamAudioSourceNode | null = null;
  let audioProcessor: ScriptProcessorNode | null = null;
  let silentGain: GainNode | null = null;
  let audioChunks: Float32Array[] = [];
  let recordingTimer: number | undefined;
  let activeAudio: HTMLAudioElement | null = null;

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

    error.value = "";
    lastTranscript.value = "";
    try {
      microphoneStream = await navigator.mediaDevices.getUserMedia({
        audio: true,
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
      audioChunks = [];
      audioProcessor.onaudioprocess = (event) => {
        audioChunks.push(
          new Float32Array(event.inputBuffer.getChannelData(0)),
        );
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

  async function stopAndTranscribe(): Promise<string | null> {
    if (!audioProcessor || !recording.value) {
      return null;
    }
    transcribing.value = true;
    error.value = "";
    try {
      const audio = await stopRecorder();
      const response = await transcribeAudio(audio);
      lastTranscript.value = response.transcript;
      transcriptionProvider.value = response.provider;
      return response.transcript;
    } catch (requestError) {
      error.value = readError(requestError, "语音识别失败，请重新录音");
      return null;
    } finally {
      transcribing.value = false;
    }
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
        await playAudio(audioSource);
      }
      else {
        playBrowserSpeech(normalized);
      }
    } catch (requestError) {
      speaking.value = false;
      error.value = readError(requestError, "语音播报失败");
    }
  }

  function cancelRecording() {
    releaseMicrophone();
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

  function stopRecorder(): Promise<Blob> {
    if (!audioContext) {
      return Promise.reject(new Error("recorder is not initialized"));
    }
    const sourceSampleRate = audioContext.sampleRate;
    const samples = mergeAudioChunks(audioChunks);
    releaseMicrophone();
    if (samples.length === 0) {
      return Promise.reject(new Error("empty audio recording"));
    }
    const resampled = resample(samples, sourceSampleRate, TARGET_SAMPLE_RATE);
    const wav = encodeWav(resampled, TARGET_SAMPLE_RATE);
    return Promise.resolve(new Blob([wav], { type: "audio/wav" }));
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
    audioChunks = [];
    recording.value = false;
  }

  function playBrowserSpeech(text: string) {
    if (!("speechSynthesis" in window)) {
      speaking.value = false;
      error.value = "占位 TTS 未返回音频，当前浏览器也不支持本地播报";
      return;
    }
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
    transcriptionProvider,
    synthesisProvider,
    recordingSupported,
    startRecording,
    stopAndTranscribe,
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

function mergeAudioChunks(chunks: Float32Array[]): Float32Array {
  const totalLength = chunks.reduce((total, chunk) => total + chunk.length, 0);
  const merged = new Float32Array(totalLength);
  let offset = 0;
  for (const chunk of chunks) {
    merged.set(chunk, offset);
    offset += chunk.length;
  }
  return merged;
}

function resample(
  samples: Float32Array,
  sourceRate: number,
  targetRate: number,
): Float32Array {
  if (sourceRate === targetRate || samples.length === 0) {
    return samples;
  }
  const ratio = sourceRate / targetRate;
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

function encodeWav(samples: Float32Array, sampleRate: number): ArrayBuffer {
  const buffer = new ArrayBuffer(44 + samples.length * 2);
  const view = new DataView(buffer);
  writeAscii(view, 0, "RIFF");
  view.setUint32(4, 36 + samples.length * 2, true);
  writeAscii(view, 8, "WAVE");
  writeAscii(view, 12, "fmt ");
  view.setUint32(16, 16, true);
  view.setUint16(20, 1, true);
  view.setUint16(22, 1, true);
  view.setUint32(24, sampleRate, true);
  view.setUint32(28, sampleRate * 2, true);
  view.setUint16(32, 2, true);
  view.setUint16(34, 16, true);
  writeAscii(view, 36, "data");
  view.setUint32(40, samples.length * 2, true);
  let offset = 44;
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

function writeAscii(view: DataView, offset: number, text: string) {
  for (let index = 0; index < text.length; index += 1) {
    view.setUint8(offset + index, text.charCodeAt(index));
  }
}
