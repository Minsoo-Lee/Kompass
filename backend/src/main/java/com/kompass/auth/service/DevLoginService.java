package com.kompass.auth.service;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.kompass.auth.domain.DevAccount;
import com.kompass.auth.dto.LoginResponse;
import com.kompass.user.domain.User;
import com.kompass.user.service.UserRegistrationService;

/** 테스트 계정으로 로그인한다. 로컬에만 있다. */
// 계정 찾기와 토큰 발급은 소셜 로그인과 같은 코드다
@Service
@Profile("local & !prod")
public class DevLoginService {

	private final UserRegistrationService userRegistrationService;

	private final TokenService tokenService;

	DevLoginService(UserRegistrationService userRegistrationService, TokenService tokenService) {
		this.userRegistrationService = userRegistrationService;
		this.tokenService = tokenService;
	}

	/** 계정을 지웠으면 처음 상태로 다시 만든다. */
	@Transactional
	public LoginResponse login(String account) {
		User user = userRegistrationService.findOrCreate(DevAccount.of(account).getInitial());
		return LoginResponse.of(tokenService.issue(user.getId()), user);
	}

}
