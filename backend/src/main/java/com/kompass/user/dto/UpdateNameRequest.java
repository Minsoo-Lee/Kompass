package com.kompass.user.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.kompass.global.util.Texts;

/** 실명 입력 요청. 앞뒤 공백을 지운 값을 검사하고 저장한다. */
public record UpdateNameRequest(
		@NotEmpty(message = UpdateNameRequest.EMPTY_REASON)
		@Size(max = 20, message = UpdateNameRequest.TOO_LONG_REASON)
		@Pattern(regexp = Texts.VISIBLE, message = Texts.INVISIBLE_REASON)
		String realName) {

	static final String EMPTY_REASON = "실명을 적어 주세요";

	static final String TOO_LONG_REASON = "실명은 20자까지 쓸 수 있어요";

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
