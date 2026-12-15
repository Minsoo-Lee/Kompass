package com.kompass.record.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.kompass.global.error.BusinessException;
import com.kompass.global.error.ErrorCode;
import com.kompass.plan.domain.Plan;
import com.kompass.plan.domain.PlanStatus;
import com.kompass.plan.domain.PlanTask;
import com.kompass.plan.repository.PlanRepository;
import com.kompass.plan.repository.PlanTaskRepository;
import com.kompass.record.domain.DailyRecord;
import com.kompass.record.domain.TaskScore;
import com.kompass.record.dto.RecordResponse;
import com.kompass.record.dto.SaveRecordRequest;
import com.kompass.record.repository.DailyRecordRepository;
import com.kompass.record.repository.TaskScoreRepository;

/** 하루 기록 쓰기와 고치기. */
@Service
public class RecordService {

	private final PlanRepository planRepository;

	private final PlanTaskRepository planTaskRepository;

	private final DailyRecordRepository dailyRecordRepository;

	private final TaskScoreRepository taskScoreRepository;

	private final Clock clock;

	RecordService(PlanRepository planRepository, PlanTaskRepository planTaskRepository,
			DailyRecordRepository dailyRecordRepository, TaskScoreRepository taskScoreRepository, Clock clock) {
		this.planRepository = planRepository;
		this.planTaskRepository = planTaskRepository;
		this.dailyRecordRepository = dailyRecordRepository;
		this.taskScoreRepository = taskScoreRepository;
		this.clock = clock;
	}

	/** 내 계획의 하루 기록을 저장한다. 같은 날짜가 이미 있으면 덮어쓴다. 오늘과 어제만, 계획 기간 안에서만 된다. */
	@Transactional
	public RecordResponse save(Long userId, Long planId, LocalDate date, SaveRecordRequest request) {
		// 계획 행을 잡아 같은 날짜의 동시 저장이 차례로 돌게 한다. 뒤의 것은 앞의 기록을 보고 덮어쓴다(유니크 위반 없음)
		Plan plan = planRepository.lockById(planId)
				.filter(found -> found.getUserId().equals(userId))
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
		if (plan.getStatus() != PlanStatus.APPROVED) {
			throw new BusinessException(ErrorCode.PLAN_NOT_RECORDABLE);
		}
		OffsetDateTime now = OffsetDateTime.now(clock).truncatedTo(ChronoUnit.MICROS);
		LocalDate today = now.toLocalDate();
		// 종료일 다음날에도 어제(종료일)는 된다 (api-spec 7장)
		if (date.isAfter(today) || date.isBefore(today.minusDays(1)) || date.isBefore(plan.getStartDate())
				|| date.isAfter(plan.getEndDate())) {
			throw new BusinessException(ErrorCode.RECORD_DATE_NOT_ALLOWED);
		}

		List<PlanTask> tasks = planTaskRepository.findByPlanIdAndDeletedAtIsNullOrderByPositionAsc(planId);
		Set<Long> taskIds = tasks.stream().map(PlanTask::getId).collect(Collectors.toSet());
		Map<Long, Integer> scores = new HashMap<>();
		for (SaveRecordRequest.Score score : request.scores()) {
			// 다른 계획의 할 일이거나 같은 할 일을 두 번 보냈다
			if (!taskIds.contains(score.taskId()) || scores.put(score.taskId(), score.score()) != null) {
				throw new BusinessException(ErrorCode.VALIDATION_ERROR);
			}
		}
		if (scores.size() != tasks.size()) {
			throw new BusinessException(ErrorCode.SCORES_INCOMPLETE);
		}

		DailyRecord record = dailyRecordRepository.findByPlanIdAndRecordDateAndDeletedAtIsNull(planId, date)
				.orElse(null);
		Map<Long, TaskScore> saved = Map.of();
		if (record == null) {
			record = dailyRecordRepository.save(new DailyRecord(planId, date, request.comment()));
		}
		else {
			record.overwrite(request.comment(), now);
			saved = taskScoreRepository.findByDailyRecordIdAndDeletedAtIsNull(record.getId()).stream()
					.collect(Collectors.toMap(TaskScore::getPlanTaskId, Function.identity()));
		}
		for (PlanTask task : tasks) {
			int score = scores.get(task.getId());
			TaskScore existing = saved.get(task.getId());
			if (existing == null) {
				taskScoreRepository.save(new TaskScore(record.getId(), task.getId(), score));
			}
			else {
				existing.changeScore(score);
			}
		}
		// 고친 시각은 UPDATE가 나갈 때 정해진다. 내보내고 나서 응답에 담는다
		dailyRecordRepository.flush();
		return new RecordResponse(date,
				tasks.stream().map(task -> new RecordResponse.Score(task.getId(), scores.get(task.getId()))).toList(),
				record.getComment(), record.getUpdatedAt());
	}

}
