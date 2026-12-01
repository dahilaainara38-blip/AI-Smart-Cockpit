package com.example.aismartcockpit.speech.service;

import com.example.aismartcockpit.common.error.BusinessException;
import com.example.aismartcockpit.speech.model.SpeechSynthesisResponse;
import com.example.aismartcockpit.speech.model.SpeechTranscriptionResponse;
import com.example.aismartcockpit.speech.provider.SpeechProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class SpeechService {

	private static final int MAX_TRANSCRIPT_LENGTH = 500;

	private final SpeechProvider speechProvider;

	public SpeechService(SpeechProvider speechProvider) {
		this.speechProvider = speechProvider;
	}

	public SpeechTranscriptionResponse transcribe(
			MultipartFile audio,
			String demoTranscript
	) {
		if (audio == null || audio.isEmpty()) {
			throw new BusinessException(
					"AUDIO_REQUIRED",
					"audio file is required",
					HttpStatus.BAD_REQUEST
			);
		}
		String contentType = audio.getContentType();
		if (contentType == null || !contentType.startsWith("audio/")) {
			throw new BusinessException(
					"UNSUPPORTED_AUDIO_TYPE",
					"audio file must use an audio content type",
					HttpStatus.UNSUPPORTED_MEDIA_TYPE
			);
		}
		if (demoTranscript != null
				&& demoTranscript.length() > MAX_TRANSCRIPT_LENGTH) {
			throw new BusinessException(
					"DEMO_TRANSCRIPT_TOO_LONG",
					"demoTranscript must not exceed 500 characters",
					HttpStatus.BAD_REQUEST
			);
		}
		return speechProvider.transcribe(audio, demoTranscript);
	}

	public SpeechSynthesisResponse synthesize(String text) {
		String normalized = text == null ? "" : text.trim();
		if (normalized.isEmpty()) {
			throw new BusinessException(
					"TEXT_REQUIRED",
					"text is required",
					HttpStatus.BAD_REQUEST
			);
		}
		if (normalized.length() > MAX_TRANSCRIPT_LENGTH) {
			throw new BusinessException(
					"TEXT_TOO_LONG",
					"text must not exceed 500 characters",
					HttpStatus.BAD_REQUEST
			);
		}
		return speechProvider.synthesize(normalized);
	}
}
