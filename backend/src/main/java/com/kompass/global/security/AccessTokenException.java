package com.kompass.global.security;

import com.kompass.global.error.ErrorCode;

/** 액세스 토큰을 쓸 수 없을 때 던지는 예외. 만료인지 잘못된 토큰인지 에러 코드로 구분한다. */
class AccessTokenException extends Exception {

	private final ErrorCode errorCode;

	AccessTokenException(ErrorCode errorCode) {
		super(errorCode.name());
		this.errorCode = errorCode;
	}

	ErrorCode getErrorCode() {
		return errorCode;
	}

}
