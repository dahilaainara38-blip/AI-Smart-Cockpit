package com.example.aismartcockpit.speech.provider;

import com.example.aismartcockpit.speech.model.SpeechSynthesisResponse;
import com.example.aismartcockpit.speech.model.SpeechTranscriptionResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@Component
@ConditionalOnProperty(
		prefix = "cockpit.speech",
		name = "provider",
		havingValue = "placeholder",
		matchIfMissing = true
)
public class PlaceholderSpeechProvider implements SpeechProvider {

	private static final String PROVIDER = "PLACEHOLDER";
	private static final String STATUS = "PLACEHOLDER";

	private final String placeholderTranscript;

	public PlaceholderSpeechProvider(
			@Value(
					"${cockpit.speech.placeholder-transcript:把空调调到24度}"
			) String placeholderTranscript
	) {
		this.placeholderTranscript = placeholderTranscript;
	}

	@Override
	public SpeechTranscriptionResponse transcribe(
			MultipartFile audio,
			String demoTranscript
	) {
		String transcript = demoTranscript == null || demoTranscript.isBlank()
				? placeholderTranscript
				: demoTranscript.trim();
		return new SpeechTranscriptionResponse(
				"ASR-" + UUID.randomUUID(),
				PROVIDER,
				STATUS,
				transcript,
				null,
				audio.getSize()
		);
	}

	@Override
	public SpeechSynthesisResponse synthesize(String text) {
		return new SpeechSynthesisResponse(
				"TTS-" + UUID.randomUUID(),
				PROVIDER,
				STATUS,
				text,
				"audio/mpeg",
				null,
				null
		);
	}
}
