package com.example.aismartcockpit.speech.controller;

import com.example.aismartcockpit.common.api.ApiResponse;
import com.example.aismartcockpit.speech.model.SpeechSynthesisRequest;
import com.example.aismartcockpit.speech.model.SpeechSynthesisResponse;
import com.example.aismartcockpit.speech.model.SpeechTranscriptionResponse;
import com.example.aismartcockpit.speech.service.SpeechService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/speech")
public class SpeechController {

	private final SpeechService speechService;

	public SpeechController(SpeechService speechService) {
		this.speechService = speechService;
	}

	@PostMapping(
			path = "/transcriptions",
			consumes = MediaType.MULTIPART_FORM_DATA_VALUE
	)
	public ApiResponse<SpeechTranscriptionResponse> transcribe(
			@RequestParam("audio") MultipartFile audio,
			@RequestParam(value = "demoTranscript", required = false)
			String demoTranscript
	) {
		return ApiResponse.ok(
				"audio transcribed by placeholder provider",
				speechService.transcribe(audio, demoTranscript)
		);
	}

	@PostMapping("/syntheses")
	public ApiResponse<SpeechSynthesisResponse> synthesize(
			@Valid @RequestBody SpeechSynthesisRequest request
	) {
		return ApiResponse.ok(
				"speech synthesized by placeholder provider",
				speechService.synthesize(request.text())
		);
	}
}
