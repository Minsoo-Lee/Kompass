package com.kompass.coachee.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.kompass.coachee.dto.CoacheeDetailResponse;
import com.kompass.coachee.dto.CoacheeResponse;
import com.kompass.coachee.service.CoacheeService;

/** 코치의 피코칭자 보기 API. 코치만 부를 수 있는 것은 SecurityConfig가 정한다. */
@RestController
class CoacheeController {

	private final CoacheeService coacheeService;

	CoacheeController(CoacheeService coacheeService) {
		this.coacheeService = coacheeService;
	}

	@GetMapping("/api/coach/coachees")
	List<CoacheeResponse> list() {
		return coacheeService.list();
	}

	@GetMapping("/api/coach/coachees/{userId}")
	CoacheeDetailResponse get(@PathVariable Long userId) {
		return coacheeService.get(userId);
	}

}
