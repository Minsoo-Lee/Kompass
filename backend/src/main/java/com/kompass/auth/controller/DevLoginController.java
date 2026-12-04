package com.kompass.auth.controller;

import jakarta.validation.Valid;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.kompass.auth.dto.DevLoginRequest;
import com.kompass.auth.dto.LoginResponse;
import com.kompass.auth.service.DevLoginService;

/** 테스트 로그인 API. 로컬에만 있다. */
@RestController
@Profile("local & !prod")
class DevLoginController {

	private final DevLoginService devLoginService;

	DevLoginController(DevLoginService devLoginService) {
		this.devLoginService = devLoginService;
	}

	@PostMapping("/api/dev/login")
	LoginResponse login(@Valid @RequestBody DevLoginRequest request) {
		return devLoginService.login(request.account());
	}

}
