package com.kompass.notification.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.kompass.notification.repository.DeviceTokenRepository;

/** 알림 받을 기기를 지운다. */
@Service
public class DeviceTokenService {

	private final DeviceTokenRepository deviceTokenRepository;

	DeviceTokenService(DeviceTokenRepository deviceTokenRepository) {
		this.deviceTokenRepository = deviceTokenRepository;
	}

	/** 그 사용자의 기기일 때만 지운다. 없으면 아무 일도 하지 않는다. */
	@Transactional
	public void delete(Long userId, String expoPushToken) {
		// PostgreSQL은 이 글자를 저장하지 못하고 오류를 낸다. 저장된 적이 없으므로 지울 것도 없다
		if (expoPushToken.indexOf('\0') >= 0) {
			return;
		}
		deviceTokenRepository.deleteOne(userId, expoPushToken);
	}

}
