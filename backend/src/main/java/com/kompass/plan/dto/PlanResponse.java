package com.kompass.plan.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import com.kompass.plan.domain.PlanPhase;

/** 응답에 나가는 계획 상세 (docs/api-spec.md 0장의 Plan). 만드는 곳은 PlanResponseAssembler 한 곳이다. */
public record PlanResponse(Long id, String goal, int durationWeeks, int totalDays, PlanPhase phase,
		LocalDate startDate, LocalDate endDate, Integer dayNumber, int recordedDays, List<Task> tasks,
		List<Rejection> rejections, Content review, Content cheer, OffsetDateTime approvedAt,
		OffsetDateTime stoppedAt, OffsetDateTime createdAt) {

	/** 매일 할 일. */
	public record Task(Long id, int position, String title) {
	}

	/** 반려 이력 하나. */
	public record Rejection(String reason, OffsetDateTime createdAt) {
	}

	/** 복기나 응원글. */
	public record Content(String content, OffsetDateTime createdAt) {
	}

}
