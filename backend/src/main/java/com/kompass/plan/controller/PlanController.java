package com.kompass.plan.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.kompass.global.security.LoginUser;
import com.kompass.plan.dto.CreatePlanRequest;
import com.kompass.plan.dto.CurrentPlanResponse;
import com.kompass.plan.dto.PendingPlanResponse;
import com.kompass.plan.dto.PlanResponse;
import com.kompass.plan.dto.PlanSummaryResponse;
import com.kompass.plan.dto.RejectPlanRequest;
import com.kompass.plan.service.PlanService;

/** 계획 API. 누가 부를 수 있는지는 SecurityConfig가 정한다. */
@RestController
class PlanController {

	private final PlanService planService;

	PlanController(PlanService planService) {
		this.planService = planService;
	}

	@PostMapping("/api/plans")
	@ResponseStatus(HttpStatus.CREATED)
	PlanResponse create(@AuthenticationPrincipal LoginUser user, @Valid @RequestBody CreatePlanRequest request) {
		return planService.create(user.id(), request);
	}

	@GetMapping("/api/plans/current")
	CurrentPlanResponse current(@AuthenticationPrincipal LoginUser user) {
		return planService.current(user.id());
	}

	@GetMapping("/api/plans")
	List<PlanSummaryResponse> history(@AuthenticationPrincipal LoginUser user) {
		return planService.history(user.id());
	}

	@GetMapping("/api/plans/{planId}")
	PlanResponse get(@AuthenticationPrincipal LoginUser user, @PathVariable Long planId) {
		return planService.get(user, planId);
	}

	@PutMapping("/api/plans/{planId}")
	PlanResponse resubmit(@AuthenticationPrincipal LoginUser user, @PathVariable Long planId,
			@Valid @RequestBody CreatePlanRequest request) {
		return planService.resubmit(user.id(), planId, request);
	}

	@PostMapping("/api/plans/{planId}/stop")
	PlanResponse stop(@AuthenticationPrincipal LoginUser user, @PathVariable Long planId) {
		return planService.stop(user.id(), planId);
	}

	@GetMapping("/api/coach/plans/pending")
	List<PendingPlanResponse> pending() {
		return planService.pending();
	}

	@PostMapping("/api/coach/plans/{planId}/approve")
	PlanResponse approve(@PathVariable Long planId) {
		return planService.approve(planId);
	}

	@PostMapping("/api/coach/plans/{planId}/reject")
	PlanResponse reject(@PathVariable Long planId, @Valid @RequestBody RejectPlanRequest request) {
		return planService.reject(planId, request);
	}

}
