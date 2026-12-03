package com.example.aismartcockpit.memory.service;

import com.example.aismartcockpit.common.error.BusinessException;
import com.example.aismartcockpit.memory.entity.MemoryCandidateEntity;
import com.example.aismartcockpit.memory.entity.MemoryChangeLogEntity;
import com.example.aismartcockpit.memory.entity.UserMemoryEntity;
import com.example.aismartcockpit.memory.entity.UserMemorySettingsEntity;
import com.example.aismartcockpit.memory.model.CandidateStatus;
import com.example.aismartcockpit.memory.model.MemoryAction;
import com.example.aismartcockpit.memory.model.MemoryCandidate;
import com.example.aismartcockpit.memory.model.MemoryCandidateView;
import com.example.aismartcockpit.memory.model.MemoryExtractionResult;
import com.example.aismartcockpit.memory.model.MemoryPreferenceView;
import com.example.aismartcockpit.memory.model.MemorySettingsView;
import com.example.aismartcockpit.memory.model.MemorySource;
import com.example.aismartcockpit.memory.model.MemoryStatus;
import com.example.aismartcockpit.memory.model.MemoryView;
import com.example.aismartcockpit.memory.repository.MemoryCandidateRepository;
import com.example.aismartcockpit.memory.repository.MemoryChangeLogRepository;
import com.example.aismartcockpit.memory.repository.UserMemoryRepository;
import com.example.aismartcockpit.memory.repository.UserMemorySettingsRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Service
public class MemoryService {

	private final UserMemoryRepository memoryRepository;
	private final MemoryCandidateRepository candidateRepository;
	private final MemoryChangeLogRepository changeLogRepository;
	private final UserMemorySettingsRepository settingsRepository;
	private final MemoryPolicy policy;
	private final MemoryExtractor extractor;
	private final ObjectMapper objectMapper;

	public MemoryService(
			UserMemoryRepository memoryRepository,
			MemoryCandidateRepository candidateRepository,
			MemoryChangeLogRepository changeLogRepository,
			UserMemorySettingsRepository settingsRepository,
			MemoryPolicy policy,
			MemoryExtractor extractor,
			ObjectMapper objectMapper
	) {
		this.memoryRepository = memoryRepository;
		this.candidateRepository = candidateRepository;
		this.changeLogRepository = changeLogRepository;
		this.settingsRepository = settingsRepository;
		this.policy = policy;
		this.extractor = extractor;
		this.objectMapper = objectMapper;
	}

	@Transactional
	public MemoryExtractionResult extractAndStore(
			String message,
			String userId,
			String vehicleId,
			String sessionId,
			String sourceMessageId
	) {
		if (!settings(userId).extractionEnabled()) {
			return MemoryExtractionResult.none();
		}
		Optional<MemoryCandidate> candidate = extractor.extract(message);
		if (candidate.isEmpty()) {
			return MemoryExtractionResult.none();
		}
		MemoryCandidate value = candidate.get();
		policy.validate(value);
		if (value.needsConfirmation()
				|| value.source() == MemorySource.INFERRED) {
			MemoryCandidateEntity saved = candidateRepository.saveAndFlush(
					new MemoryCandidateEntity(
							userId,
							vehicleId,
							value.memoryKey(),
							value.valueJson(),
							value.source(),
							BigDecimal.valueOf(value.confidence()),
							sessionId,
							sourceMessageId
					)
			);
			writeLog(
					saved.getId(),
					userId,
					MemoryAction.CREATE,
					null,
					candidateJson(saved),
					"SYSTEM",
					"inferred preference awaits confirmation"
			);
			return new MemoryExtractionResult(
					true,
					true,
					value.memoryKey(),
					"我理解您可能希望长期采用这个设置。请在记忆管理中确认或拒绝。"
			);
		}

		UserMemoryEntity memory = upsert(
				userId,
				vehicleId,
				value.memoryKey(),
				value.valueJson(),
				value.source(),
				value.confidence(),
				MemoryStatus.ACTIVE,
				sessionId,
				sourceMessageId
		);
		return new MemoryExtractionResult(
				true,
				false,
				memory.getMemoryKey(),
				"已记住您的长期偏好，今后可按此设置执行。"
		);
	}

	@Transactional
	public List<MemoryView> listActive(String userId) {
		expireDueMemories(userId);
		return memoryRepository
				.findByUserIdAndStatusOrderByUpdatedAtDesc(
						userId,
						MemoryStatus.ACTIVE
				)
				.stream()
				.map(this::view)
				.toList();
	}

	@Transactional(readOnly = true)
	public List<MemoryCandidateView> listPending(String userId) {
		return candidateRepository
				.findByUserIdAndStatusOrderByUpdatedAtDesc(
						userId,
						CandidateStatus.PENDING
				)
				.stream()
				.map(this::candidateView)
				.toList();
	}

	@Transactional
	public MemoryView confirmCandidate(String id, String userId) {
		MemoryCandidateEntity candidate = requireCandidate(id, userId);
		if (candidate.getStatus() != CandidateStatus.PENDING) {
			throw conflict("memory candidate is not pending");
		}
		UserMemoryEntity memory = upsert(
				userId,
				candidate.getVehicleId(),
				candidate.getMemoryKey(),
				candidate.getValueJson(),
				candidate.getSource(),
				candidate.getConfidence().doubleValue(),
				MemoryStatus.ACTIVE,
				candidate.getSourceSessionId(),
				candidate.getSourceMessageId()
		);
		candidate.approve();
		candidateRepository.saveAndFlush(candidate);
		writeLog(
				memory.getId(),
				userId,
				MemoryAction.CONFIRM,
				null,
				memoryJson(memory),
				"USER",
				"candidate confirmed"
		);
		return view(memory);
	}

	@Transactional
	public void rejectCandidate(String id, String userId) {
		MemoryCandidateEntity candidate = requireCandidate(id, userId);
		if (candidate.getStatus() != CandidateStatus.PENDING) {
			throw conflict("memory candidate is not pending");
		}
		candidate.reject();
		candidateRepository.saveAndFlush(candidate);
		writeLog(
				candidate.getId(),
				userId,
				MemoryAction.REJECT,
				candidateJson(candidate),
				null,
				"USER",
				"candidate rejected"
		);
	}

	@Transactional
	public MemoryView update(
			String id,
			String userId,
			JsonNode value
	) {
		UserMemoryEntity memory = requireMemory(id, userId);
		if (value == null || !value.isObject()) {
			throw new BusinessException(
					"INVALID_MEMORY",
					"memory value must be a JSON object",
					HttpStatus.BAD_REQUEST
			);
		}
		String before = memoryJson(memory);
		MemoryCandidate candidate = new MemoryCandidate(
				memory.getMemoryKey(),
				objectMapper.writeValueAsString(value),
				MemorySource.EXPLICIT,
				1.0,
				false
		);
		policy.validate(candidate);
		memory.replaceValue(
				candidate.valueJson(),
				MemorySource.EXPLICIT,
				BigDecimal.ONE,
				MemoryStatus.ACTIVE,
				memory.getSourceSessionId(),
				memory.getSourceMessageId()
		);
		memoryRepository.saveAndFlush(memory);
		writeLog(
				memory.getId(),
				userId,
				MemoryAction.UPDATE,
				before,
				memoryJson(memory),
				"USER",
				"memory edited by user"
		);
		return view(memory);
	}

	@Transactional
	public void delete(String id, String userId) {
		UserMemoryEntity memory = requireMemory(id, userId);
		writeLog(
				memory.getId(),
				userId,
				MemoryAction.DELETE,
				memoryJson(memory),
				null,
				"USER",
				"memory deleted by user"
		);
		memoryRepository.delete(memory);
	}

	@Transactional
	public List<MemoryPreferenceView> activePreferences(
			String userId,
			String vehicleId
	) {
		if (!settings(userId).retrievalEnabled()) {
			return List.of();
		}
		expireDueMemories(userId);
		return memoryRepository
				.findByUserIdAndStatusOrderByUpdatedAtDesc(
						userId,
						MemoryStatus.ACTIVE
				)
				.stream()
				.filter(memory -> "*".equals(memory.getVehicleId())
						|| vehicleId.equals(memory.getVehicleId()))
				.limit(3)
				.map(memory -> policy.view(
						memory.getMemoryKey(),
						memory.getValueJson()
				))
				.toList();
	}

	@Transactional
	public MemorySettingsView settings(String userId) {
		return settingsRepository.findById(userId)
				.map(settings -> new MemorySettingsView(
						settings.isExtractionEnabled(),
						settings.isRetrievalEnabled()
				))
				.orElseGet(() -> {
					UserMemorySettingsEntity settings =
							settingsRepository.saveAndFlush(
									new UserMemorySettingsEntity(userId)
							);
					return new MemorySettingsView(
							settings.isExtractionEnabled(),
							settings.isRetrievalEnabled()
					);
				});
	}

	@Transactional
	public MemorySettingsView updateSettings(
			String userId,
			boolean extractionEnabled,
			boolean retrievalEnabled
	) {
		UserMemorySettingsEntity settings = settingsRepository.findById(userId)
				.orElseGet(() -> new UserMemorySettingsEntity(userId));
		settings.update(extractionEnabled, retrievalEnabled);
		settingsRepository.saveAndFlush(settings);
		return new MemorySettingsView(extractionEnabled, retrievalEnabled);
	}

	private UserMemoryEntity upsert(
			String userId,
			String vehicleId,
			String key,
			String valueJson,
			MemorySource source,
			double confidence,
			MemoryStatus status,
			String sessionId,
			String messageId
	) {
		Optional<UserMemoryEntity> existing =
				memoryRepository.findByUserIdAndVehicleIdAndMemoryKey(
						userId,
						vehicleId,
						key
				);
		UserMemoryEntity memory;
		MemoryAction action;
		String before = null;
		if (existing.isPresent()) {
			memory = existing.get();
			before = memoryJson(memory);
			memory.replaceValue(
					valueJson,
					source,
					BigDecimal.valueOf(confidence),
					status,
					sessionId,
					messageId
			);
			action = MemoryAction.UPDATE;
		}
		else {
			memory = new UserMemoryEntity(
					userId,
					vehicleId,
					key,
					valueJson,
					source,
					BigDecimal.valueOf(confidence),
					status,
					sessionId,
					messageId,
					null
			);
			action = MemoryAction.CREATE;
		}
		memoryRepository.saveAndFlush(memory);
		writeLog(
				memory.getId(),
				userId,
				action,
				before,
				memoryJson(memory),
				"SYSTEM",
				"explicit preference stored"
		);
		return memory;
	}

	private void expireDueMemories(String userId) {
		List<UserMemoryEntity> active = memoryRepository
				.findByUserIdAndStatusOrderByUpdatedAtDesc(
						userId,
						MemoryStatus.ACTIVE
				);
		for (UserMemoryEntity memory : active) {
			if (memory.getExpiresAt() != null
					&& !memory.getExpiresAt().isAfter(java.time.LocalDateTime.now())) {
				memory.expire(java.time.LocalDateTime.now());
				memoryRepository.save(memory);
			}
		}
	}

	private MemoryView view(UserMemoryEntity memory) {
		MemoryPreferenceView preference = policy.view(
				memory.getMemoryKey(),
				memory.getValueJson()
		);
		return new MemoryView(
				memory.getId(),
				memory.getMemoryKey(),
				preference.value(),
				preference.displayValue(),
				memory.getSource(),
				memory.getStatus(),
				memory.getConfidence(),
				memory.getSourceSessionId(),
				memory.getCreatedAt(),
				memory.getUpdatedAt(),
				memory.getExpiresAt()
		);
	}

	private MemoryCandidateView candidateView(MemoryCandidateEntity candidate) {
		MemoryPreferenceView preference = policy.view(
				candidate.getMemoryKey(),
				candidate.getValueJson()
		);
		return new MemoryCandidateView(
				candidate.getId(),
				candidate.getMemoryKey(),
				preference.value(),
				preference.displayValue(),
				candidate.getSource(),
				candidate.getStatus(),
				candidate.getConfidence(),
				candidate.getSourceSessionId(),
				candidate.getCreatedAt()
		);
	}

	private UserMemoryEntity requireMemory(String id, String userId) {
		return memoryRepository.findByIdAndUserId(id, userId)
				.orElseThrow(() -> new BusinessException(
						"MEMORY_NOT_FOUND",
						"memory does not exist",
						HttpStatus.NOT_FOUND
				));
	}

	private MemoryCandidateEntity requireCandidate(String id, String userId) {
		return candidateRepository.findByIdAndUserId(id, userId)
				.orElseThrow(() -> new BusinessException(
						"MEMORY_CANDIDATE_NOT_FOUND",
						"memory candidate does not exist",
						HttpStatus.NOT_FOUND
				));
	}

	private void writeLog(
			String memoryId,
			String userId,
			MemoryAction action,
			String beforeJson,
			String afterJson,
			String actor,
			String reason
	) {
		changeLogRepository.saveAndFlush(new MemoryChangeLogEntity(
				memoryId,
				userId,
				action,
				beforeJson,
				afterJson,
				actor,
				reason
		));
	}

	private String memoryJson(UserMemoryEntity memory) {
		return objectMapper.writeValueAsString(memory);
	}

	private String candidateJson(MemoryCandidateEntity candidate) {
		return objectMapper.writeValueAsString(candidate);
	}

	private BusinessException conflict(String message) {
		return new BusinessException(
				"MEMORY_STATE_CONFLICT",
				message,
				HttpStatus.CONFLICT
		);
	}
}
