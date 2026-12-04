package com.kompass.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.kompass.global.security.LoginUser;
import com.kompass.user.domain.UserRole;
import com.kompass.user.domain.UserStatus;

/** 토큰 없이 로그인한 것으로 두고 시험할 때 쓰는 사용자. */
public final class TestUsers {

	private TestUsers() {
	}

	public static RequestPostProcessor activeCoachee() {
		LoginUser user = new LoginUser(1L, UserRole.COACHEE, UserStatus.ACTIVE);
		return authentication(UsernamePasswordAuthenticationToken.authenticated(user, null, user.authorities()));
	}

}
