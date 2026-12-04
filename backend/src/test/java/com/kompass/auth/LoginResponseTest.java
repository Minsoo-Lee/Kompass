package com.kompass.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.kompass.auth.dto.IssuedTokens;
import com.kompass.auth.dto.LoginResponse;
import com.kompass.auth.dto.LogoutRequest;
import com.kompass.auth.dto.RefreshRequest;
import com.kompass.user.domain.SocialProvider;
import com.kompass.user.domain.UserRole;
import com.kompass.user.domain.UserStatus;
import com.kompass.user.dto.UserResponse;

/** 토큰이 담긴 값을 글자로 바꿔도 토큰이 보이지 않는지 시험한다. */
class LoginResponseTest {

	@Test
	void 글자로_바꾸면_토큰과_실명이_없다() {
		UserResponse user = new UserResponse(7L, UserRole.COACHEE, UserStatus.ACTIVE, "김민지", SocialProvider.KAKAO);

		assertThat(new LoginResponse("access-value", "refresh-value", user).toString())
				.doesNotContain("access-value", "refresh-value", "김민지").contains("7");
		assertThat(new IssuedTokens("access-value", "refresh-value").toString())
				.doesNotContain("access-value", "refresh-value");
	}

	@Test
	void 요청을_글자로_바꿔도_토큰이_없다() {
		assertThat(new RefreshRequest("refresh-value").toString()).doesNotContain("refresh-value");
		assertThat(new LogoutRequest("refresh-value", "push-value").toString())
				.doesNotContain("refresh-value", "push-value");
	}

}
