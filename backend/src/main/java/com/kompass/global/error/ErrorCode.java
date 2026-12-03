package com.kompass.global.error;

import org.springframework.http.HttpStatus;

/** 에러 코드마다 HTTP 상태와 화면 문구를 모아 둔 목록. */
// docs/api-spec.md 12장. message는 화면에 그대로 보인다
public enum ErrorCode {

	VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "입력한 내용을 확인해 주세요"),
	UNSUPPORTED_PROVIDER(HttpStatus.BAD_REQUEST, "지원하지 않는 로그인 방법이에요"),
	RECORD_DATE_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "계획 기간 안의 오늘과 어제만 기록할 수 있어요"),
	SCORES_INCOMPLETE(HttpStatus.BAD_REQUEST, "모든 할 일에 점수를 매겨 주세요"),

	UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "로그인이 필요해요"),
	TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "잠시 후 다시 시도해 주세요"),
	INVALID_SOCIAL_TOKEN(HttpStatus.UNAUTHORIZED, "로그인하지 못했어요. 다시 시도해 주세요"),
	INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "로그인이 풀렸어요. 다시 로그인해 주세요"),

	FORBIDDEN(HttpStatus.FORBIDDEN, "이 기능을 사용할 수 없어요"),
	SIGNUP_NOT_APPROVED(HttpStatus.FORBIDDEN, "코치가 가입을 승인하면 사용할 수 있어요"),
	COACH_CANNOT_WITHDRAW(HttpStatus.FORBIDDEN, "코치는 탈퇴할 수 없어요"),

	NOT_FOUND(HttpStatus.NOT_FOUND, "찾을 수 없어요"),

	NAME_ALREADY_SET(HttpStatus.CONFLICT, "이미 실명을 입력했어요"),
	NOT_PENDING_SIGNUP(HttpStatus.CONFLICT, "가입 승인을 기다리는 사람이 아니에요"),
	PLAN_ALREADY_EXISTS(HttpStatus.CONFLICT, "지금 계획이 끝나야 새 계획을 쓸 수 있어요"),
	PLAN_NOT_REJECTED(HttpStatus.CONFLICT, "반려된 계획만 고쳐서 다시 낼 수 있어요"),
	PLAN_NOT_STOPPABLE(HttpStatus.CONFLICT, "진행 중인 계획만 중단할 수 있어요"),
	PLAN_NOT_PENDING(HttpStatus.CONFLICT, "승인을 기다리는 계획이 아니에요"),
	PLAN_NOT_RECORDABLE(HttpStatus.CONFLICT, "지금은 이 계획에 기록할 수 없어요"),
	REVIEW_NOT_AVAILABLE(HttpStatus.CONFLICT, "지금은 복기를 쓸 수 없어요"),
	CHEER_NOT_AVAILABLE(HttpStatus.CONFLICT, "지금은 응원글을 쓸 수 없어요"),

	INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "문제가 생겼어요. 잠시 후 다시 시도해 주세요");

	private final HttpStatus status;

	private final String message;

	ErrorCode(HttpStatus status, String message) {
		this.status = status;
		this.message = message;
	}

	/** 프레임워크가 정한 HTTP 상태를 12장의 코드로 바꾼다. 400번대 나머지(405, 415 등)는 모두 400으로 답한다. */
	static ErrorCode fromStatus(int status) {
		return switch (status) {
			case 401 -> UNAUTHORIZED;
			case 403 -> FORBIDDEN;
			case 404 -> NOT_FOUND;
			default -> status >= 400 && status < 500 ? VALIDATION_ERROR : INTERNAL_ERROR;
		};
	}

	public HttpStatus getStatus() {
		return status;
	}

	public String getMessage() {
		return message;
	}

}
