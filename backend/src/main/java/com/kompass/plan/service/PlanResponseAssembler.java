package com.kompass.plan.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import org.springframework.stereotype.Component;

import com.kompass.plan.domain.Plan;
import com.kompass.plan.domain.PlanPhase;
import com.kompass.plan.dto.PlanResponse;
import com.kompass.plan.dto.PlanSummaryResponse;
import com.kompass.plan.repository.PlanRejectionRepository;
import com.kompass.plan.repository.PlanTaskRepository;

/** 계획 응답(Plan, PlanSummary)을 만드는 유일한 곳. 트랜잭션 안에서 부른다. */
@Component
public class PlanResponseAssembler {

	private final PlanTaskRepository planTaskRepository;

	private final PlanRejectionRepository planRejectionRepository;

	private final Clock clock;

	PlanResponseAssembler(PlanTaskRepository planTaskRepository, PlanRejectionRepository planRejectionRepository,
			Clock clock) {
		this.planTaskRepository = planTaskRepository;
		this.planRejectionRepository = planRejectionRepository;
		this.clock = clock;
	}

	public PlanResponse assemble(Plan plan) {
		LocalDate today = LocalDate.now(clock);
		PlanPhase phase = plan.phase(today);
		// 진행 중일 때만 몇째 날인지 준다. 시작일이 1일째다
		Integer dayNumber = phase == PlanPhase.IN_PROGRESS
				? (int) ChronoUnit.DAYS.between(plan.getStartDate(), today) + 1
				: null;
		return new PlanResponse(plan.getId(), plan.getGoal(), plan.getDurationWeeks(), plan.getDurationWeeks() * 7,
				phase, plan.getStartDate(), plan.getEndDate(), dayNumber, recordedDays(plan),
				planTaskRepository.findByPlanIdAndDeletedAtIsNullOrderByPositionAsc(plan.getId()).stream()
						.map(task -> new PlanResponse.Task(task.getId(), task.getPosition(), task.getTitle()))
						.toList(),
				planRejectionRepository.findByPlanIdAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(plan.getId())
						.stream()
						.map(rejection -> new PlanResponse.Rejection(rejection.getReason(), rejection.getCreatedAt()))
						.toList(),
				// TODO(5단계): 복기와 응원글을 붙인다
				null, null, plan.getApprovedAt(), plan.getStoppedAt(), plan.getCreatedAt());
	}

	public PlanSummaryResponse summarize(Plan plan) {
		return new PlanSummaryResponse(plan.getId(), plan.getGoal(), plan.getDurationWeeks(),
				plan.phase(LocalDate.now(clock)), plan.getStartDate(), plan.getEndDate(), recordedDays(plan));
	}

	// TODO(4단계): daily_records에서 이 계획의 기록한 날 수를 센다
	private int recordedDays(Plan plan) {
		return 0;
	}

}
