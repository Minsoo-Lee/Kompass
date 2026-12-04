package com.kompass.auth.dto;

/** 새로 발급한 토큰 두 개. */
public record IssuedTokens(String accessToken, String refreshToken) {

	/** 로그에 토큰이 남지 않게 한다. */
	@Override
	public String toString() {
		return "IssuedTokens[토큰 숨김]";
	}

}
