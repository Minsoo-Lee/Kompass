package com.kompass.user.service;

import java.time.OffsetDateTime;

import com.kompass.user.domain.SocialProvider;
import com.kompass.user.domain.UserRole;
import com.kompass.user.domain.UserStatus;

/** 사용자가 없을 때 만들 처음 상태. */
public record NewUser(UserRole role, UserStatus status, String realName, SocialProvider provider,
		String providerUserId, OffsetDateTime approvedAt) {

	/** 처음 로그인한 사람은 실명 입력 전의 피코칭자다. */
	static NewUser firstLogin(SocialProvider provider, String providerUserId) {
		return new NewUser(UserRole.COACHEE, UserStatus.NAME_REQUIRED, null, provider, providerUserId, null);
	}

}
