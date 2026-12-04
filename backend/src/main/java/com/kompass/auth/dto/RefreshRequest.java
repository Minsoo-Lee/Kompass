package com.kompass.auth.dto;

import jakarta.validation.constraints.NotBlank;

/** 토큰 갱신 요청. */
public record RefreshRequest(@NotBlank(message = RefreshRequest.REASON) String refreshToken) {

	static final String REASON = "리프레시 토큰을 보내 주세요";

	/** Spring은 자세한 로그에 요청을 적는다. 토큰이 남지 않게 한다. */
	@Override
	public String toString() {
		return "RefreshRequest[토큰 숨김]";
	}

}
