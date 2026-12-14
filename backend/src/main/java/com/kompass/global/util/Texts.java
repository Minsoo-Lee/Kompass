package com.kompass.global.util;

/** 요청 글자를 다듬는 도구. */
public final class Texts {

	// 제어 글자(Cc), 폭 없는 서식 글자(Cf), 한글 채움 글자(U+3164, U+115F, U+1160, U+FFA0), 줄/문단 구분(Zl, Zp)
	private static final String INVISIBLE = "\\p{Cc}\\p{Cf}\\u3164\\u115F\\u1160\\uFFA0\\p{Zl}\\p{Zp}";

	// 이모지를 잇는 글자: ZWJ(U+200D, 🏃‍♂️ 같은 이모지)와 태그 글자(U+E0020~U+E007F, 잉글랜드 깃발 같은 이모지)
	private static final String EMOJI_JOINERS = "\\u200D\\x{E0020}-\\x{E007F}";

	/** 실명용. 보이지 않는 글자를 모두 막는다. {@code @Pattern(regexp = Texts.VISIBLE, message = Texts.INVISIBLE_REASON)}로 쓴다. */
	public static final String VISIBLE = "[^" + INVISIBLE + "]*";

	/** 목표와 할 일용. VISIBLE에 이모지를 잇는 글자만 더 받는다. */
	// 이모지를 쓰게 하려고 더 받되, 맨 앞에는 못 오게 해 그 글자만 있는 글은 막는다
	public static final String VISIBLE_OR_EMOJI = "(?![" + EMOJI_JOINERS + "])[[^" + INVISIBLE + "][" + EMOJI_JOINERS + "]]*";

	/** 반려 사유처럼 여러 줄로 쓰는 글용. VISIBLE_OR_EMOJI에 줄바꿈(\n)만 더 받는다. \r 같은 다른 제어 글자는 막는다. */
	public static final String MULTILINE_VISIBLE_OR_EMOJI = "(?![" + EMOJI_JOINERS + "])[[^" + INVISIBLE + "]["
			+ EMOJI_JOINERS + "]\\n]*";

	public static final String INVISIBLE_REASON = "보이지 않는 글자는 쓸 수 없어요";

	private Texts() {
	}

	/** 앞뒤 공백을 지운다. strip이 지우는 공백(전각 공백 U+3000 포함)에 더해 strip이 남기는 NBSP(U+00A0, U+2007, U+202F)도 지운다. */
	// 정규식은 가운데 긴 공백 묶음에서 길이의 제곱만큼 느려져서 앞뒤에서 인덱스를 옮긴다
	public static String trim(String s) {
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

}
