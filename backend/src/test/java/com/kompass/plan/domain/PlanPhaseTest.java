package com.kompass.plan.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** status와 오늘 날짜로 계획 단계 8가지가 맞게 나오는지 시험한다. */
class PlanPhaseTest {

	// 4주 계획: 11월 25일 승인, 11월 26일 시작, 12월 23일 종료 (docs/api-spec.md 0장 예시)
	private static final LocalDate START = LocalDate.parse("2026-11-26");

	private static final LocalDate END = LocalDate.parse("2026-12-23");

	@ParameterizedTest(name = "{0}, {1} -> {2}")
	@CsvSource({
			"PENDING,2026-11-24T09:30:00+09:00,PENDING",
			"REJECTED,2026-11-24T20:10:00+09:00,REJECTED",
			"APPROVED,2026-11-25T19:00:00+09:00,APPROVED",
			"APPROVED,2026-11-25T23:59:59.999+09:00,APPROVED",
			"APPROVED,2026-11-26T00:00:00+09:00,IN_PROGRESS",
			"APPROVED,2026-12-07T12:00:00+09:00,IN_PROGRESS",
			"APPROVED,2026-12-23T23:59:59.999+09:00,IN_PROGRESS",
			"APPROVED,2026-12-24T00:00:00+09:00,REVIEW_PENDING",
			"APPROVED,2027-03-01T09:00:00+09:00,REVIEW_PENDING",
			"REVIEWED,2026-12-24T10:00:00+09:00,CHEER_PENDING",
			"COMPLETED,2026-12-25T10:00:00+09:00,COMPLETED",
			"STOPPED,2026-12-01T10:00:00+09:00,STOPPED" })
	void 상태와_한국_날짜로_단계를_계산한다(PlanStatus status, String now, PlanPhase expected) {
		Clock clock = Clock.fixed(OffsetDateTime.parse(now).toInstant(), ZoneId.of("Asia/Seoul"));
		LocalDate today = LocalDate.now(clock);
		boolean hasDates = status != PlanStatus.PENDING && status != PlanStatus.REJECTED;

		assertThat(PlanPhase.of(status, hasDates ? START : null, hasDates ? END : null, today)).isEqualTo(expected);
	}

}
