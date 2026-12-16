package com.kompass.coachee.dto;

import com.kompass.plan.domain.PlanPhase;

/** 코치의 피코칭자 목록 항목 (docs/api-spec.md GET /api/coach/coachees). 계획이 없으면 currentPlan은 null이다. */
public record CoacheeResponse(Long userId, String realName, CoacheeBadge badge, CurrentPlan currentPlan) {

	public record CurrentPlan(Long id, String goal, PlanPhase phase, int durationWeeks, Integer dayNumber,
			int totalDays) {
	}

	/** Spring은 자세한 로그에 응답을 적는다. 실명이 남지 않게 한다. */
	@Override
	public String toString() {
		return "CoacheeResponse[userId=" + userId + ", badge=" + badge + ", 실명 숨김]";
	}

}
