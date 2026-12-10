package com.kompass.user.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 실명 입력 요청. 앞뒤 공백을 지운 값을 검사하고 저장한다. */
public record UpdateNameRequest(
		@NotNull(message = UpdateNameRequest.REASON)
		@Size(min = 1, max = 20, message = UpdateNameRequest.REASON)
		// 제어 글자(Cc), 폭 없는 서식 글자(Cf), 한글 채움 글자(U+3164, U+115F, U+1160, U+FFA0), 줄/문단 구분(Zl, Zp)은 받지 않는다
		@Pattern(regexp = "[^\\p{Cc}\\p{Cf}\\u3164\\u115F\\u1160\\uFFA0\\p{Zl}\\p{Zp}]*", message = UpdateNameRequest.INVISIBLE_REASON)
		String realName) {

	static final String REASON = "1~20자로 적어 주세요";

	static final String INVISIBLE_REASON = "보이지 않는 글자는 쓸 수 없어요";

	// strip이 지우는 공백(전각 공백 U+3000 포함)에 더해 strip이 남기는 NBSP(U+00A0, U+2007, U+202F)도 앞뒤에서 지운다
	public UpdateNameRequest {
		realName = trim(realName);
	}

	// 정규식은 가운데 긴 공백 묶음에서 길이의 제곱만큼 느려져서 앞뒤에서 인덱스를 옮긴다
	private static String trim(String s) {
		if (s == null) {
			return null;
		}
		int start = 0;
		int end = s.length();
		while (start < end && isBlank(s.codePointAt(start))) {
			start += Character.charCount(s.codePointAt(start));
		}
		while (end > start && isBlank(s.codePointBefore(end))) {
			end -= Character.charCount(s.codePointBefore(end));
		}
		return s.substring(start, end);
	}

	private static boolean isBlank(int cp) {
		return Character.isWhitespace(cp) || Character.isSpaceChar(cp);
	}

	/** Spring은 자세한 로그에 요청을 적는다. 실명이 남지 않게 한다. */
	@Override
	public String toString() {
		return "UpdateNameRequest[실명 숨김]";
	}

}
