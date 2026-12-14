package com.kompass.plan.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.kompass.global.util.Texts;

/** 계획 반려 요청. 사유는 앞뒤 공백을 지운 값을 검사하고 저장한다. 가운데 줄바꿈과 이모지는 쓸 수 있다. */
public record RejectPlanRequest(
		@NotNull(message = RejectPlanRequest.REASON)
		@Size(min = 1, max = 300, message = RejectPlanRequest.REASON)
		@Pattern(regexp = Texts.MULTILINE_VISIBLE_OR_EMOJI, message = Texts.INVISIBLE_REASON) String reason) {

	static final String REASON = "1~300자로 적어 주세요";

	public RejectPlanRequest {
		reason = Texts.trim(reason);
	}

}
