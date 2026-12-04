package com.kompass.auth.controller;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.kompass.auth.dto.IssuedTokens;
import com.kompass.auth.dto.LogoutRequest;
import com.kompass.auth.dto.RefreshRequest;
import com.kompass.auth.service.LogoutService;
import com.kompass.auth.service.TokenService;
import com.kompass.global.security.LoginUser;

/** 토큰 갱신과 로그아웃 API. */
@RestController
class AuthController {

	private final TokenService tokenService;

	private final LogoutService logoutService;

	AuthController(TokenService tokenService, LogoutService logoutService) {
		this.tokenService = tokenService;
		this.logoutService = logoutService;
	}

	@PostMapping("/api/auth/refresh")
	IssuedTokens refresh(@Valid @RequestBody RefreshRequest request) {
		return tokenService.refresh(request.refreshToken());
	}

	@PostMapping("/api/auth/logout")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void logout(@AuthenticationPrincipal LoginUser user, @Valid @RequestBody LogoutRequest request) {
		logoutService.logout(user.id(), request);
	}

}
