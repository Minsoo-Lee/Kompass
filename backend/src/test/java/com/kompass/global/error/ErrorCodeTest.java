package com.kompass.global.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/** 에러 코드 22개의 HTTP 상태와 문구를 시험한다. */
class ErrorCodeTest {

	// docs/api-spec.md 12장을 그대로 옮긴 것
	private static final Map<Integer, String> SPEC = Map.of(
			400, "VALIDATION_ERROR UNSUPPORTED_PROVIDER RECORD_DATE_NOT_ALLOWED SCORES_INCOMPLETE",
			401, "UNAUTHORIZED TOKEN_EXPIRED INVALID_SOCIAL_TOKEN INVALID_REFRESH_TOKEN",
			403, "FORBIDDEN SIGNUP_NOT_APPROVED COACH_CANNOT_WITHDRAW",
			404, "NOT_FOUND",
			409, "NAME_ALREADY_SET NOT_PENDING_SIGNUP PLAN_ALREADY_EXISTS PLAN_NOT_REJECTED PLAN_NOT_STOPPABLE "
					+ "PLAN_NOT_PENDING PLAN_NOT_RECORDABLE REVIEW_NOT_AVAILABLE CHEER_NOT_AVAILABLE",
			500, "INTERNAL_ERROR");

	@Test
	void 코드_22개와_HTTP_상태가_명세와_같다() {
		Map<String, Integer> expected = SPEC.entrySet().stream()
				.flatMap(entry -> Arrays.stream(entry.getValue().split(" "))
						.map(name -> Map.entry(name, entry.getKey())))
				.collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
		Map<String, Integer> actual = Arrays.stream(ErrorCode.values())
				.collect(Collectors.toMap(Enum::name, code -> code.getStatus().value()));

		assertThat(actual).hasSize(22).isEqualTo(expected);
	}

	@ParameterizedTest
	@EnumSource
	void 문구는_한국어이고_영어가_없다(ErrorCode code) {
		assertThat(code.getMessage()).containsPattern("[가-힣]").doesNotContainPattern("[A-Za-z]");
	}

	@Test
	void 검증_오류_문구는_정해져_있다() {
		assertThat(ErrorCode.VALIDATION_ERROR.getMessage()).isEqualTo("입력한 내용을 확인해 주세요");
	}

	@Test
	void 실명_중복_입력_문구() {
		assertThat(ErrorCode.NAME_ALREADY_SET.getMessage()).isEqualTo("이미 실명을 입력했어요");
	}

	@Test
	void 토큰_만료_문구() {
		assertThat(ErrorCode.TOKEN_EXPIRED.getMessage()).isEqualTo("잠시 후 다시 시도해 주세요");
	}

	@ParameterizedTest
	@CsvSource({ "400,VALIDATION_ERROR", "401,UNAUTHORIZED", "403,FORBIDDEN", "404,NOT_FOUND", "405,VALIDATION_ERROR",
			"406,VALIDATION_ERROR", "415,VALIDATION_ERROR", "500,INTERNAL_ERROR", "503,INTERNAL_ERROR" })
	void 프레임워크의_상태를_명세의_코드로_바꾼다(int status, ErrorCode expected) {
		assertThat(ErrorCode.fromStatus(status)).isEqualTo(expected);
	}

}
