package com.kompass.user.dto;

import com.kompass.user.domain.SocialProvider;
import com.kompass.user.domain.User;
import com.kompass.user.domain.UserRole;
import com.kompass.user.domain.UserStatus;

/** 응답에 나가는 사용자 (docs/api-spec.md 0장의 User). */
public record UserResponse(Long id, UserRole role, UserStatus status, String realName, SocialProvider provider) {

	public static UserResponse from(User user) {
		return new UserResponse(user.getId(), user.getRole(), user.getStatus(), user.getRealName(),
				user.getProvider());
	}

	/** Spring은 자세한 로그에 응답을 적는다. 실명이 남지 않게 한다. */
	@Override
	public String toString() {
		return "UserResponse[id=" + id + ", role=" + role + ", status=" + status + ", 실명 숨김]";
	}

}
