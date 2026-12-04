package com.kompass.auth.dto;

import jakarta.validation.constraints.NotBlank;

/** 로그아웃 요청. 알림 토큰은 없어도 된다. */
public record LogoutRequest(@NotBlank(message = RefreshRequest.REASON) String refreshToken, String expoPushToken) {

	/** Spring은 자세한 로그에 요청을 적는다. 토큰이 남지 않게 한다. */
	@Override
	public String toString() {
		return "LogoutRequest[토큰 숨김]";
	}

}
