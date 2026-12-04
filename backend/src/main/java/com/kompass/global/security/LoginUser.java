package com.kompass.global.security;

import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.AuthorityUtils;

import com.kompass.user.domain.User;
import com.kompass.user.domain.UserRole;
import com.kompass.user.domain.UserStatus;

/** 지금 요청을 보낸 사용자. 컨트롤러는 {@code @AuthenticationPrincipal LoginUser}로 받는다. */
public record LoginUser(Long id, UserRole role, UserStatus status) {

	static final String COACH = "COACH";

	/** 가입이 승인된 피코칭자. */
	static final String COACHEE = "COACHEE";

	/** 실명 입력 전이거나 가입 승인을 기다리는 피코칭자. */
	static final String UNAPPROVED = "UNAPPROVED";

	static LoginUser from(User user) {
		return new LoginUser(user.getId(), user.getRole(), user.getStatus());
	}

	public List<GrantedAuthority> authorities() {
		return AuthorityUtils.createAuthorityList(authority());
	}

	// status는 피코칭자에게만 뜻이 있다. 코치는 역할만 본다
	private String authority() {
		if (role == UserRole.COACH) {
			return COACH;
		}
		return status == UserStatus.ACTIVE ? COACHEE : UNAPPROVED;
	}

	boolean isUnapproved() {
		return authority().equals(UNAPPROVED);
	}

}
