package com.kompass.plan.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.kompass.global.util.Texts;

/** 계획 반려 요청. 사유는 앞뒤 공백을 지운 값을 검사하고 저장한다. 가운데 줄바꿈과 이모지는 쓸 수 있다. */
public record RejectPlanRequest(
		@NotEmpty(message = RejectPlanRequest.EMPTY_REASON)
		@Size(max = 300, message = RejectPlanRequest.TOO_LONG_REASON)
		@Pattern(regexp = Texts.MULTILINE_VISIBLE_OR_EMOJI, message = Texts.INVISIBLE_REASON) String reason) {

	static final String EMPTY_REASON = "반려 사유를 적어 주세요";

	static final String TOO_LONG_REASON = "반려 사유는 300자까지 쓸 수 있어요";

	public RejectPlanRequest {
		reason = Texts.trim(reason);
	}

}
