package com.kompass.auth.domain;

import java.time.OffsetDateTime;
import java.util.Arrays;

import com.kompass.user.domain.SocialProvider;
import com.kompass.user.domain.UserRole;
import com.kompass.user.domain.UserStatus;
import com.kompass.user.service.NewUser;

/** 테스트 계정과 처음 상태 (docs/api-spec.md 14장). */
// 값은 db/local/R__dev_accounts.sql과 같아야 한다
public enum DevAccount {

	COACH("coach", UserRole.COACH, UserStatus.ACTIVE, "테스트코치"),
	COACHEE1("coachee1", UserRole.COACHEE, UserStatus.ACTIVE, "테스트일"),
	COACHEE2("coachee2", UserRole.COACHEE, UserStatus.ACTIVE, "테스트이"),
	NEWBIE("newbie", UserRole.COACHEE, UserStatus.NAME_REQUIRED, null);

	private final String account;

	private final NewUser initial;

	DevAccount(String account, UserRole role, UserStatus status, String realName) {
		this.account = account;
		this.initial = new NewUser(role, status, realName, SocialProvider.KAKAO, "dev-" + account,
				status == UserStatus.ACTIVE ? approvedAt() : null);
	}

	// enum 생성자는 자기 static 필드를 바로 쓸 수 없다
	private static OffsetDateTime approvedAt() {
		return OffsetDateTime.parse("2026-11-26T09:00:00+09:00");
	}

	public static DevAccount of(String account) {
		return Arrays.stream(values())
				.filter(value -> value.account.equals(account))
				.findFirst()
				.orElseThrow(() -> new IllegalArgumentException("없는 테스트 계정: " + account));
	}

	public String getAccount() {
		return account;
	}

	public NewUser getInitial() {
		return initial;
	}

}
