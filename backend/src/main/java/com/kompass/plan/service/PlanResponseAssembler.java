package com.kompass.plan.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.kompass.plan.domain.Plan;
import com.kompass.plan.domain.PlanPhase;
import com.kompass.plan.dto.PlanResponse;
import com.kompass.plan.dto.PlanSummaryResponse;
import com.kompass.plan.repository.PlanRejectionRepository;
import com.kompass.plan.repository.PlanTaskRepository;
import com.kompass.record.repository.DailyRecordRepository;
import com.kompass.record.repository.DailyRecordRepository.RecordedDays;
import com.kompass.review.domain.Review;
import com.kompass.review.repository.CheerRepository;
import com.kompass.review.repository.ReviewRepository;

/** 계획 응답(Plan, PlanSummary)을 만드는 유일한 곳. 트랜잭션 안에서 부른다. */
@Component
public class PlanResponseAssembler {

	private final PlanTaskRepository planTaskRepository;

	private final PlanRejectionRepository planRejectionRepository;

	private final DailyRecordRepository dailyRecordRepository;

	private final ReviewRepository reviewRepository;

	private final CheerRepository cheerRepository;

	private final Clock clock;

	PlanResponseAssembler(PlanTaskRepository planTaskRepository, PlanRejectionRepository planRejectionRepository,
			DailyRecordRepository dailyRecordRepository, ReviewRepository reviewRepository,
			CheerRepository cheerRepository, Clock clock) {
		this.planTaskRepository = planTaskRepository;
		this.planRejectionRepository = planRejectionRepository;
		this.dailyRecordRepository = dailyRecordRepository;
		this.reviewRepository = reviewRepository;
		this.cheerRepository = cheerRepository;
		this.clock = clock;
	}

	public PlanResponse assemble(Plan plan) {
		LocalDate today = LocalDate.now(clock);
		PlanPhase phase = plan.phase(today);
		Review review = reviewRepository.findByPlanIdAndDeletedAtIsNull(plan.getId()).orElse(null);
		PlanResponse.Content cheer = review == null ? null
				: cheerRepository.findByReviewIdAndDeletedAtIsNull(review.getId())
						.map(found -> new PlanResponse.Content(found.getContent(), found.getCreatedAt()))
						.orElse(null);
		return new PlanResponse(plan.getId(), plan.getGoal(), plan.getDurationWeeks(), plan.getDurationWeeks() * 7,
				phase, plan.getStartDate(), plan.getEndDate(), plan.dayNumber(today),
				(int) dailyRecordRepository.countByPlanIdAndDeletedAtIsNull(plan.getId()),
				planTaskRepository.findByPlanIdAndDeletedAtIsNullOrderByPositionAsc(plan.getId()).stream()
						.map(task -> new PlanResponse.Task(task.getId(), task.getPosition(), task.getTitle()))
						.toList(),
				planRejectionRepository.findByPlanIdAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(plan.getId())
						.stream()
						.map(rejection -> new PlanResponse.Rejection(rejection.getReason(), rejection.getCreatedAt()))
						.toList(),
				review == null ? null : new PlanResponse.Content(review.getContent(), review.getCreatedAt()),
				cheer, plan.getApprovedAt(), plan.getStoppedAt(), plan.getCreatedAt());
	}

	/** 계획 여러 개의 요약. 기록한 날 수는 계획 수와 상관없이 쿼리 한 번으로 센다. 순서는 받은 대로다. */
	public List<PlanSummaryResponse> summarize(List<Plan> plans) {
		if (plans.isEmpty()) {
			return List.of();
		}
		LocalDate today = LocalDate.now(clock);
		Map<Long, Long> recordedDays = dailyRecordRepository
				.countByPlanIds(plans.stream().map(Plan::getId).toList()).stream()
				.collect(Collectors.toMap(RecordedDays::getPlanId, RecordedDays::getDays));
		return plans.stream()
				.map(plan -> new PlanSummaryResponse(plan.getId(), plan.getGoal(), plan.getDurationWeeks(),
						plan.phase(today), plan.getStartDate(), plan.getEndDate(),
						recordedDays.getOrDefault(plan.getId(), 0L).intValue()))
				.toList();
	}

}
