package com.kompass.auth.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.kompass.auth.dto.LogoutRequest;
import com.kompass.notification.service.DeviceTokenService;
import com.kompass.user.repository.UserRepository;

/** 한 기기에서 로그아웃한다. */
@Service
public class LogoutService {

	private final UserRepository userRepository;

	private final TokenService tokenService;

	private final DeviceTokenService deviceTokenService;

	LogoutService(UserRepository userRepository, TokenService tokenService, DeviceTokenService deviceTokenService) {
		this.userRepository = userRepository;
		this.tokenService = tokenService;
		this.deviceTokenService = deviceTokenService;
	}

	/** 본인의 행만 지운다. 지울 행이 없어도 성공이다. */
	@Transactional
	public void logout(Long userId, LogoutRequest request) {
		// 동시에 탈퇴하면 서로 기다리다 오류가 난다. 사용자 행을 먼저 잡아 막는다
		userRepository.lockAgainstDelete(userId);
		tokenService.revoke(userId, request.refreshToken());
		if (request.expoPushToken() != null) {
			deviceTokenService.delete(userId, request.expoPushToken());
		}
	}

}
