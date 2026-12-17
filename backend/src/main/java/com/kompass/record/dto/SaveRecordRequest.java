package com.kompass.record.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.kompass.global.util.Texts;

/** 하루 기록 저장 요청. 하루 한마디는 앞뒤 공백을 지운 값을 검사하고 저장한다. 가운데 줄바꿈과 이모지는 쓸 수 있다. */
// 하루 한마디는 필수다(민수 결정). api-spec 7장의 "선택, 0~300자"와 다르다
public record SaveRecordRequest(
		@NotNull(message = SaveRecordRequest.SCORES_REASON) List<@NotNull(message = SaveRecordRequest.SCORES_REASON) @Valid Score> scores,
		@NotEmpty(message = SaveRecordRequest.COMMENT_EMPTY_REASON)
		@Size(max = 300, message = SaveRecordRequest.COMMENT_TOO_LONG_REASON)
		@Pattern(regexp = Texts.MULTILINE_VISIBLE_OR_EMOJI, message = Texts.INVISIBLE_REASON) String comment) {

	static final String SCORES_REASON = "모든 할 일에 점수를 매겨 주세요";

	static final String SCORE_REASON = "0~10점으로 매겨 주세요";

	static final String COMMENT_EMPTY_REASON = "하루 한마디를 적어 주세요";

	static final String COMMENT_TOO_LONG_REASON = "하루 한마디는 300자까지 쓸 수 있어요";

	public SaveRecordRequest {
		comment = Texts.trim(comment);
	}

	/** 할 일 하나의 점수. */
	public record Score(
			@NotNull(message = SaveRecordRequest.SCORES_REASON) Long taskId,
			@NotNull(message = SaveRecordRequest.SCORE_REASON)
			@Min(value = 0, message = SaveRecordRequest.SCORE_REASON)
			@Max(value = 10, message = SaveRecordRequest.SCORE_REASON) Integer score) {
	}

}
