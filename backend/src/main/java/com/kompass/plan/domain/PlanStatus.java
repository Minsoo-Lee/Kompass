package com.kompass.plan.domain;

import java.util.List;

/** DB에 저장하는 계획 상태. 날짜로 바뀌는 단계는 {@link PlanPhase}로 계산한다. */
public enum PlanStatus {

	PENDING, REJECTED, APPROVED, STOPPED, REVIEWED, COMPLETED;

	/** 끝나지 않은 계획. 이 상태의 계획이 있으면 새 계획을 만들지 못한다 (docs/db-design.md plans). */
	public static final List<PlanStatus> UNFINISHED = List.of(PENDING, REJECTED, APPROVED, REVIEWED);

	/** 끝난 계획. 지난 계획 목록에 나온다 (docs/api-spec.md GET /api/plans). */
	public static final List<PlanStatus> FINISHED = List.of(COMPLETED, STOPPED);

}
