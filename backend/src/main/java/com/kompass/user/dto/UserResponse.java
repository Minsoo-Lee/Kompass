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

}
