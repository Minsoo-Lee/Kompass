package com.kompass.auth.dto;

import com.kompass.user.domain.User;
import com.kompass.user.dto.UserResponse;

/** 로그인 응답. 테스트 로그인과 소셜 로그인이 함께 쓴다. */
public record LoginResponse(String accessToken, String refreshToken, UserResponse user) {

	public static LoginResponse of(IssuedTokens tokens, User user) {
		return new LoginResponse(tokens.accessToken(), tokens.refreshToken(), UserResponse.from(user));
	}

	/** Spring은 자세한 로그에 응답을 적는다. 토큰과 실명이 남지 않게 한다. */
	@Override
	public String toString() {
		return "LoginResponse[userId=" + user.id() + ", 토큰 숨김]";
	}

}
