package com.kompass.review.controller;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.kompass.global.security.LoginUser;
import com.kompass.plan.dto.PlanResponse;
import com.kompass.review.dto.WriteCheerRequest;
import com.kompass.review.dto.WriteReviewRequest;
import com.kompass.review.service.ReviewService;

/** 복기와 응원글 API. 누가 부를 수 있는지는 SecurityConfig가 정한다. */
@RestController
class ReviewController {

	private final ReviewService reviewService;

	ReviewController(ReviewService reviewService) {
		this.reviewService = reviewService;
	}

	@PostMapping("/api/plans/{planId}/review")
	@ResponseStatus(HttpStatus.CREATED)
	PlanResponse write(@AuthenticationPrincipal LoginUser user, @PathVariable Long planId,
			@Valid @RequestBody WriteReviewRequest request) {
		return reviewService.write(user.id(), planId, request);
	}

	@PostMapping("/api/coach/plans/{planId}/cheer")
	@ResponseStatus(HttpStatus.CREATED)
	PlanResponse cheer(@PathVariable Long planId, @Valid @RequestBody WriteCheerRequest request) {
		return reviewService.cheer(planId, request);
	}

}
