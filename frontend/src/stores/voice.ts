import { computed, ref } from "vue";
import { defineStore } from "pinia";
import {
  synthesizeSpeech,
  transcribeAudio,
} from "../api/speech";

const RECORDING_MIME_TYPES = [
  "audio/webm;codecs=opus",
  "audio/mp4",
  "audio/webm",
  "audio/ogg;codecs=opus",
];

export const useVoiceStore = defineStore("voice", () => {
  const recording = ref(false);
  const transcribing = ref(false);
  const speaking = ref(false);
  const elapsedSeconds = ref(0);
  const error = ref("");
  const lastTranscript = ref("");
  const transcriptionProvider = ref("");
  const synthesisProvider = ref("");

  let mediaRecorder: MediaRecorder | null = null;
  let microphoneStream: MediaStream | null = null;
  let audioChunks: Blob[] = [];
  let recordingTimer: number | undefined;
  let activeAudio: HTMLAudioElement | null = null;

  const recordingSupported = computed(() =>
    typeof window !== "undefined" &&
    "MediaRecorder" in window &&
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
      const mimeType = RECORDING_MIME_TYPES.find((type) =>
        MediaRecorder.isTypeSupported(type),
      );
      mediaRecorder = new MediaRecorder(
        microphoneStream,
        mimeType ? { mimeType } : undefined,
      );
      audioChunks = [];
      mediaRecorder.addEventListener("dataavailable", (event) => {
        if (event.data.size > 0) {
          audioChunks.push(event.data);
        }
      });
      mediaRecorder.start();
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
    if (!mediaRecorder || !recording.value) {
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
    if (mediaRecorder?.state === "recording") {
      mediaRecorder.stop();
    }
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
    const recorder = mediaRecorder;
    if (!recorder) {
      return Promise.reject(new Error("recorder is not initialized"));
    }
    return new Promise((resolve, reject) => {
      recorder.addEventListener(
        "stop",
        () => {
          const type = recorder.mimeType || audioChunks[0]?.type || "audio/webm";
          const audio = new Blob(audioChunks, { type });
          releaseMicrophone();
          if (audio.size === 0) {
            reject(new Error("empty audio recording"));
            return;
          }
          resolve(audio);
        },
        { once: true },
      );
      recorder.addEventListener(
        "error",
        () => reject(new Error("audio recorder failed")),
        { once: true },
      );
      recorder.stop();
    });
  }

  function releaseMicrophone() {
    if (recordingTimer) {
      window.clearInterval(recordingTimer);
      recordingTimer = undefined;
    }
    microphoneStream?.getTracks().forEach((track) => track.stop());
    microphoneStream = null;
    mediaRecorder = null;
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
      response?: { data?: { message?: string } };
    }).response;
    if (response?.data?.message) {
      return response.data.message;
    }
  }
  return fallback;
}
