package com.kompass.user.controller;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.kompass.global.security.LoginUser;
import com.kompass.user.dto.UpdateNameRequest;
import com.kompass.user.dto.UserResponse;
import com.kompass.user.service.UserService;

/** 내 정보, 실명 입력, 탈퇴 API. */
@RestController
class UserController {

	private final UserService userService;

	UserController(UserService userService) {
		this.userService = userService;
	}

	@GetMapping("/api/users/me")
	UserResponse getMe(@AuthenticationPrincipal LoginUser user) {
		return userService.getMe(user.id());
	}

	@PutMapping("/api/users/me/name")
	UserResponse setName(@AuthenticationPrincipal LoginUser user, @Valid @RequestBody UpdateNameRequest request) {
		return userService.setName(user.id(), request.realName());
	}

	@DeleteMapping("/api/users/me")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void withdraw(@AuthenticationPrincipal LoginUser user) {
		userService.withdraw(user.id());
	}

}
