package com.kompass.plan.dto;

import java.time.OffsetDateTime;
import java.util.List;

/** 코치의 승인 대기 계획 목록 항목 (docs/api-spec.md GET /api/coach/plans/pending). */
public record PendingPlanResponse(Long planId, Long userId, String realName, String goal, int durationWeeks,
		List<PlanResponse.Task> tasks, OffsetDateTime submittedAt, boolean resubmitted) {
}
