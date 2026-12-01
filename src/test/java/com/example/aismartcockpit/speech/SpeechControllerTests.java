package com.example.aismartcockpit.speech;

import com.example.aismartcockpit.speech.controller.SpeechController;
import com.example.aismartcockpit.speech.provider.PlaceholderSpeechProvider;
import com.example.aismartcockpit.speech.service.SpeechService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SpeechController.class)
@Import({SpeechService.class, PlaceholderSpeechProvider.class})
@TestPropertySource(properties =
		"cockpit.speech.placeholder-transcript=把空调调到24度")
class SpeechControllerTests {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void placeholderProviderReturnsConfiguredTranscript() throws Exception {
		MockMultipartFile audio = new MockMultipartFile(
				"audio",
				"voice.webm",
				"audio/webm",
				new byte[] {1, 2, 3, 4}
		);

		mockMvc.perform(multipart("/api/v1/speech/transcriptions").file(audio))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.success").value(true))
				.andExpect(jsonPath("$.data.provider").value("PLACEHOLDER"))
				.andExpect(jsonPath("$.data.status").value("PLACEHOLDER"))
				.andExpect(jsonPath("$.data.transcript").value("把空调调到24度"))
				.andExpect(jsonPath("$.data.audioBytes").value(4));
	}

	@Test
	void demoTranscriptCanDriveVoiceWorkflowWithoutCloudAsr() throws Exception {
		MockMultipartFile audio = new MockMultipartFile(
				"audio",
				"voice.webm",
				"audio/webm",
				new byte[] {1}
		);

		mockMvc.perform(multipart("/api/v1/speech/transcriptions")
						.file(audio)
						.param("demoTranscript", "打开座椅通风"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.transcript").value("打开座椅通风"))
				.andExpect(jsonPath("$.data.confidence").doesNotExist());
	}

	@Test
	void rejectsNonAudioUpload() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"audio",
				"voice.txt",
				"text/plain",
				"not audio".getBytes()
		);

		mockMvc.perform(multipart("/api/v1/speech/transcriptions").file(file))
				.andExpect(status().isUnsupportedMediaType())
				.andExpect(jsonPath("$.code").value("UNSUPPORTED_AUDIO_TYPE"));
	}

	@Test
	void placeholderSynthesisReturnsNoAudioPayload() throws Exception {
		mockMvc.perform(post("/api/v1/speech/syntheses")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"text\":\"空调已设置为24摄氏度\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.provider").value("PLACEHOLDER"))
				.andExpect(jsonPath("$.data.status").value("PLACEHOLDER"))
				.andExpect(jsonPath("$.data.text").value("空调已设置为24摄氏度"))
				.andExpect(jsonPath("$.data.audioUrl").doesNotExist())
				.andExpect(jsonPath("$.data.audioBase64").doesNotExist());
	}
}
