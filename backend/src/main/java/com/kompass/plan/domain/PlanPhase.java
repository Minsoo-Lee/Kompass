package com.kompass.plan.domain;

import java.time.LocalDate;

/** 응답에 나가는 계획 단계 (docs/api-spec.md 0장). status와 날짜로 계산한다. */
public enum PlanPhase {

	PENDING, REJECTED, APPROVED, IN_PROGRESS, REVIEW_PENDING, CHEER_PENDING, COMPLETED, STOPPED;

	/** 계획 단계를 계산하는 유일한 곳. today는 부르는 쪽이 Clock 빈에서 구한다. */
	public static PlanPhase of(PlanStatus status, LocalDate startDate, LocalDate endDate, LocalDate today) {
		return switch (status) {
			case PENDING -> PENDING;
			case REJECTED -> REJECTED;
			case APPROVED -> today.isBefore(startDate) ? APPROVED
					: today.isAfter(endDate) ? REVIEW_PENDING : IN_PROGRESS;
			case REVIEWED -> CHEER_PENDING;
			case COMPLETED -> COMPLETED;
			case STOPPED -> STOPPED;
		};
	}

}
