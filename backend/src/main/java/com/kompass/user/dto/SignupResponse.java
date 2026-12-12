package com.kompass.user.dto;

import java.time.OffsetDateTime;

import com.kompass.user.domain.SocialProvider;
import com.kompass.user.domain.User;

/** 가입 승인을 기다리는 사람 (docs/api-spec.md 4장). */
public record SignupResponse(Long userId, String realName, SocialProvider provider, OffsetDateTime requestedAt) {

	// 가입 요청 시각은 첫 로그인이 아니라 실명을 제출한 시각이다
	public static SignupResponse from(User user) {
		return new SignupResponse(user.getId(), user.getRealName(), user.getProvider(), user.getNameCreatedAt());
	}

	/** Spring은 자세한 로그에 응답을 적는다. 실명이 남지 않게 한다. */
	@Override
	public String toString() {
		return "SignupResponse[userId=" + userId + ", provider=" + provider + ", requestedAt=" + requestedAt
				+ ", 실명 숨김]";
	}

}
