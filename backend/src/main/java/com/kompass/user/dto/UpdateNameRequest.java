package com.kompass.user.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.kompass.global.util.Texts;

/** 실명 입력 요청. 앞뒤 공백을 지운 값을 검사하고 저장한다. */
public record UpdateNameRequest(
		@NotNull(message = UpdateNameRequest.REASON)
		@Size(min = 1, max = 20, message = UpdateNameRequest.REASON)
		@Pattern(regexp = Texts.VISIBLE, message = Texts.INVISIBLE_REASON)
		String realName) {

	static final String REASON = "1~20자로 적어 주세요";

	// strip이 지우는 공백(전각 공백 U+3000 포함)에 더해 strip이 남기는 NBSP(U+00A0, U+2007, U+202F)도 앞뒤에서 지운다
	public UpdateNameRequest {
		realName = Texts.trim(realName);
	}

	/** Spring은 자세한 로그에 요청을 적는다. 실명이 남지 않게 한다. */
	@Override
	public String toString() {
		return "UpdateNameRequest[실명 숨김]";
	}

}
