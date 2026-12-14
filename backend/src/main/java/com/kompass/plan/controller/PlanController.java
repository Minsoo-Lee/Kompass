package com.kompass.plan.controller;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.kompass.global.security.LoginUser;
import com.kompass.plan.dto.CreatePlanRequest;
import com.kompass.plan.dto.PlanResponse;
import com.kompass.plan.service.PlanService;

/** 피코칭자의 계획 API. */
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

}
