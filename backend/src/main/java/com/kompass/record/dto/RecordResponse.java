package com.kompass.record.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** 응답에 나가는 하루 기록 (docs/api-spec.md 0장의 Record). 점수는 할 일 순서(position)대로다. */
public record RecordResponse(LocalDate date, List<Score> scores, String comment, OffsetDateTime updatedAt) {

	public record Score(Long taskId, int score) {
	}

}
