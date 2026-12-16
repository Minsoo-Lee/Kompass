package com.kompass.plan.dto;

/** GET /api/plans/current 응답. 계획이 없으면 plan은 null이다. */
public record CurrentPlanResponse(PlanResponse plan, boolean todayRecorded, boolean yesterdayRecorded) {
}
