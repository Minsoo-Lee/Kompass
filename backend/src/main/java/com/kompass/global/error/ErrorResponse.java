package com.kompass.global.error;

import java.util.List;

/** 모든 에러 응답이 쓰는 본문 형식. */
public record ErrorResponse(String code, String message, List<FieldError> fieldErrors) {

	/** 문제가 된 요청 칸과 그 이유. */
	public record FieldError(String field, String reason) {
	}

	public static ErrorResponse of(ErrorCode code) {
		return of(code, List.of());
	}

	public static ErrorResponse of(ErrorCode code, List<FieldError> fieldErrors) {
		return new ErrorResponse(code.name(), code.getMessage(), fieldErrors);
	}

}
