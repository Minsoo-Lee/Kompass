package com.kompass.user.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.kompass.user.dto.SignupResponse;
import com.kompass.user.dto.UserResponse;
import com.kompass.user.service.SignupService;

/** 코치의 가입 승인 API. 코치만 부르는 것은 보안 설정이 정한다. */
@RestController
class SignupController {

	private final SignupService signupService;

	SignupController(SignupService signupService) {
		this.signupService = signupService;
	}

	@GetMapping("/api/coach/signups")
	List<SignupResponse> list() {
		return signupService.list();
	}

	@PostMapping("/api/coach/signups/{userId}/approve")
	UserResponse approve(@PathVariable Long userId) {
		return signupService.approve(userId);
	}

	@PostMapping("/api/coach/signups/{userId}/reject")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void reject(@PathVariable Long userId) {
		signupService.reject(userId);
	}

}
