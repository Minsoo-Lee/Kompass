package com.kompass.auth.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** 테스트 로그인 요청. */
public record DevLoginRequest(
		@NotNull(message = DevLoginRequest.REASON)
		@Pattern(regexp = "coach|coachee1|coachee2|newbie", message = DevLoginRequest.REASON)
		String account) {

	static final String REASON = "coach, coachee1, coachee2, newbie 중 하나를 적어 주세요";

}
