package com.example.aismartcockpit.speech.provider;

import com.example.aismartcockpit.speech.model.SpeechSynthesisResponse;
import com.example.aismartcockpit.speech.model.SpeechTranscriptionResponse;
import org.springframework.web.multipart.MultipartFile;

public interface SpeechProvider {

	SpeechTranscriptionResponse transcribe(
			MultipartFile audio,
			String demoTranscript
	);

	SpeechSynthesisResponse synthesize(String text);
}
