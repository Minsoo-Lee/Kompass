package com.kompass.coachee.dto;

/** 코치 목록의 상태 뱃지 (docs/api-spec.md 9장). 앞의 셋은 코치가 할 일이 있는 뱃지다. */
public enum CoacheeBadge {

	SIGNUP_PENDING, PLAN_PENDING, CHEER_PENDING, IN_PROGRESS, NO_PLAN;

	public boolean waitsForCoach() {
		return this == SIGNUP_PENDING || this == PLAN_PENDING || this == CHEER_PENDING;
	}

}
