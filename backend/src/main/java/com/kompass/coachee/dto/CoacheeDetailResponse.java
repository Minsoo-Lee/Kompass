package com.kompass.coachee.dto;

import java.util.List;

import com.kompass.plan.dto.PlanResponse;
import com.kompass.plan.dto.PlanSummaryResponse;
import com.kompass.user.dto.UserResponse;

/** 코치의 피코칭자 상세 (docs/api-spec.md GET /api/coach/coachees/{userId}). */
public record CoacheeDetailResponse(UserResponse user, PlanResponse currentPlan, List<PlanSummaryResponse> pastPlans) {
}
