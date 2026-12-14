package com.kompass.plan.dto;

import java.time.LocalDate;

import com.kompass.plan.domain.PlanPhase;

/** 응답에 나가는 지난 계획 요약 (docs/api-spec.md 0장의 PlanSummary). 만드는 곳은 PlanResponseAssembler 한 곳이다. */
public record PlanSummaryResponse(Long id, String goal, int durationWeeks, PlanPhase phase, LocalDate startDate,
		LocalDate endDate, int recordedDays) {
}
