package com.kompass.review.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.kompass.global.util.Texts;

/** 복기 쓰기 요청. 앞뒤 공백을 지운 값을 검사하고 저장한다. 가운데 줄바꿈과 이모지는 쓸 수 있다. */
public record WriteReviewRequest(
		@NotEmpty(message = WriteReviewRequest.EMPTY_REASON)
		@Size(max = 2000, message = WriteReviewRequest.TOO_LONG_REASON)
		@Pattern(regexp = Texts.MULTILINE_VISIBLE_OR_EMOJI, message = Texts.INVISIBLE_REASON) String content) {

	static final String EMPTY_REASON = "복기를 적어 주세요";

	static final String TOO_LONG_REASON = "복기는 2000자까지 쓸 수 있어요";

	public WriteReviewRequest {
		content = Texts.trim(content);
	}

}
