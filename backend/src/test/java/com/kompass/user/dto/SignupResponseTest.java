package com.kompass.user.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;

import org.junit.jupiter.api.Test;

import com.kompass.user.domain.SocialProvider;

class SignupResponseTest {

	@Test
	void 글자로_바꾸면_실명이_없다() {
		SignupResponse response = new SignupResponse(7L, "김민지", SocialProvider.KAKAO,
				OffsetDateTime.parse("2026-11-28T10:00:00+09:00"));

		assertThat(response.toString()).doesNotContain("김민지").contains("7", "실명 숨김");
	}

}
