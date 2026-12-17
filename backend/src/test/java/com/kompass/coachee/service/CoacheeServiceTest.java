package com.kompass.coachee.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.kompass.coachee.dto.CoacheeBadge;
import com.kompass.coachee.dto.CoacheeDetailResponse;
import com.kompass.coachee.dto.CoacheeResponse;
import com.kompass.global.error.BusinessException;
import com.kompass.global.error.ErrorCode;
import com.kompass.plan.domain.PlanPhase;
import com.kompass.support.IntegrationTest;

import jakarta.persistence.EntityManagerFactory;

/** 코치의 피코칭자 목록과 상세를 서비스에서 시험한다. 오늘은 2026-11-24(한국)이다. */
@IntegrationTest
class CoacheeServiceTest {

	@MockitoBean
	private Clock clock;

	@Autowired
	private CoacheeService service;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private EntityManagerFactory entityManagerFactory;

	@BeforeEach
	void 시계를_고정한다() {
		Mockito.when(clock.getZone()).thenReturn(ZoneId.of("Asia/Seoul"));
		Mockito.when(clock.instant()).thenReturn(Instant.from(OffsetDateTime.parse("2026-11-24T09:30:00+09:00")));
	}

	@AfterEach
	void 사용자를_지운다() {
		jdbc.update("DELETE FROM users");
	}

	@Test
	void 단계마다_뱃지를_정한다() {
		long signup = user("PENDING", "가입", "2026-11-20T10:00:00+09:00");
		long pending = active("승인");
		plan(pending, "PENDING", null, "2026-11-21T10:00:00+09:00");
		long cheer = active("응원");
		review(plan(cheer, "REVIEWED", "2026-10-20", "2026-10-18T10:00:00+09:00"), "2026-11-17T10:00:00+09:00");
		long progress = active("진행");
		plan(progress, "APPROVED", "2026-11-20", "2026-11-18T10:00:00+09:00");
		long approved = active("내일");
		plan(approved, "APPROVED", "2026-11-25", "2026-11-18T10:00:00+09:00");
		long reviewPending = active("복기");
		plan(reviewPending, "APPROVED", "2026-10-20", "2026-10-18T10:00:00+09:00");
		long none = active("없음");
		long rejected = active("반려");
		plan(rejected, "REJECTED", null, "2026-11-18T10:00:00+09:00");
		long completed = active("완료");
		plan(completed, "COMPLETED", "2026-10-20", "2026-10-18T10:00:00+09:00");
		long stopped = active("중단");
		plan(stopped, "STOPPED", "2026-11-01", "2026-10-30T10:00:00+09:00");

		assertThat(service.list())
				.extracting(CoacheeResponse::userId, CoacheeResponse::badge,
						row -> row.currentPlan() == null ? null : row.currentPlan().phase())
				.containsExactlyInAnyOrder(
						tuple(signup, CoacheeBadge.SIGNUP_PENDING, null),
						tuple(pending, CoacheeBadge.PLAN_PENDING, PlanPhase.PENDING),
						tuple(cheer, CoacheeBadge.CHEER_PENDING, PlanPhase.CHEER_PENDING),
						tuple(progress, CoacheeBadge.IN_PROGRESS, PlanPhase.IN_PROGRESS),
						tuple(approved, CoacheeBadge.IN_PROGRESS, PlanPhase.APPROVED),
						tuple(reviewPending, CoacheeBadge.IN_PROGRESS, PlanPhase.REVIEW_PENDING),
						tuple(none, CoacheeBadge.NO_PLAN, null),
						tuple(rejected, CoacheeBadge.NO_PLAN, PlanPhase.REJECTED),
						tuple(completed, CoacheeBadge.NO_PLAN, PlanPhase.COMPLETED),
						tuple(stopped, CoacheeBadge.NO_PLAN, PlanPhase.STOPPED));
	}

	@Test
	void 가장_최근_계획으로_뱃지와_요약을_정한다() {
		long me = active("민지");
		plan(me, "COMPLETED", "2026-10-20", "2026-10-18T10:00:00+09:00");
		long latest = plan(me, "APPROVED", "2026-11-20", "2026-11-18T10:00:00+09:00");
		jdbc.update("UPDATE plans SET deleted_at = now() WHERE id = ?",
				plan(me, "PENDING", null, "2026-11-23T10:00:00+09:00"));

		CoacheeResponse row = service.list().getFirst();
		assertThat(row.badge()).isEqualTo(CoacheeBadge.IN_PROGRESS);
		assertThat(row.currentPlan()).isEqualTo(
				new CoacheeResponse.CurrentPlan(latest, "목표", PlanPhase.IN_PROGRESS, 4, 5, 28));
	}

	@Test
	void 기다리는_세_뱃지는_섞어서_오래_기다린_순이고_나머지는_이름순이다() {
		long progressB = active("나영");
		plan(progressB, "APPROVED", "2026-11-20", "2026-11-18T10:00:00+09:00");
		long noPlanA = active("가람");
		long progressA = active("가람");
		plan(progressA, "APPROVED", "2026-11-20", "2026-11-18T10:00:00+09:00");
		long cheer = active("하늘");
		review(plan(cheer, "REVIEWED", "2026-10-20", "2026-10-18T10:00:00+09:00"), "2026-11-21T10:00:00+09:00");
		long pendingLate = active("다솜");
		plan(pendingLate, "PENDING", null, "2026-11-23T10:00:00+09:00");
		long signupLate = user("PENDING", "라온", "2026-11-22T10:00:00+09:00");
		long pendingEarly = active("마루");
		plan(pendingEarly, "PENDING", null, "2026-11-19T10:00:00+09:00");
		long signupEarly = user("PENDING", "바다", "2026-11-20T10:00:00+09:00");
		// 응원 대기와 같은 시각이면 사용자 id 순이다
		long signupSame = user("PENDING", "사랑", "2026-11-21T10:00:00+09:00");
		long noPlanB = active("나리");

		assertThat(service.list()).extracting(CoacheeResponse::userId).containsExactly(
				pendingEarly, signupEarly, cheer, signupSame, signupLate, pendingLate,
				progressA, progressB, noPlanA, noPlanB);
	}

	@Test
	void 복기_행이_없는_응원_대기는_기다리는_묶음의_맨_뒤다() {
		long progress = active("가람");
		plan(progress, "APPROVED", "2026-11-20", "2026-11-18T10:00:00+09:00");
		long noReview = active("나영");
		plan(noReview, "REVIEWED", "2026-10-20", "2026-10-18T10:00:00+09:00");
		long pendingLate = active("다솜");
		plan(pendingLate, "PENDING", null, "2026-11-23T10:00:00+09:00");
		long cheer = active("하늘");
		review(plan(cheer, "REVIEWED", "2026-10-20", "2026-10-18T10:00:00+09:00"), "2026-11-21T10:00:00+09:00");
		long signup = user("PENDING", "바다", "2026-11-20T10:00:00+09:00");

		assertThat(service.list()).extracting(CoacheeResponse::userId, CoacheeResponse::badge).containsExactly(
				tuple(signup, CoacheeBadge.SIGNUP_PENDING),
				tuple(cheer, CoacheeBadge.CHEER_PENDING),
				tuple(pendingLate, CoacheeBadge.PLAN_PENDING),
				tuple(noReview, CoacheeBadge.CHEER_PENDING),
				tuple(progress, CoacheeBadge.IN_PROGRESS));
	}

	@Test
	void 이름은_한글_영문_대문자_영문_소문자_그_밖의_글자_순으로_글자마다_비교한다() {
		long other = active("1번");
		long lowerAdam = active("adam");
		long zoeFirst = active("Zoe");
		long zoeSecond = active("Zoe");
		long adam = active("Adam");
		long mixedAb = active("Ab");
		long upperAb = active("AB");
		long minsu = active("김민수");
		long minShort = active("김민");
		// 앞 글자가 같으면 묶음 순서는 그다음 글자로 다시 따진다
		long kimLower = active("김a");
		long kimUpper = active("김A");

		assertThat(service.list()).extracting(CoacheeResponse::userId).containsExactly(
				minShort, minsu, kimUpper, kimLower, upperAb, mixedAb, adam, zoeFirst, zoeSecond, lowerAdam, other);
	}

	@Test
	void 이름_비교는_이모지_빈_문자열_전각_글자도_예외_없이_정렬한다() {
		// 😀은 서로게이트 쌍이다. 코드 포인트(U+1F600)로 비교해 전각 Ａ(U+FF21) 뒤에 온다
		List<String> names = new ArrayList<>(List.of("😀a", "Ａ", "😀", "a", "", "1", "A", "가"));
		names.sort(CoacheeService::compareNames);
		assertThat(names).containsExactly("", "가", "A", "a", "1", "Ａ", "😀", "😀a");

		assertThat(CoacheeService.compareNames("", "")).isZero();
		assertThat(CoacheeService.compareNames("😀", "😀")).isZero();
		// 전각 Ａ는 영문 대문자가 아니라 그 밖의 글자다
		assertThat(CoacheeService.compareNames("z", "Ａ")).isNegative();
		for (String a : names) {
			for (String b : names) {
				assertThat(Integer.signum(CoacheeService.compareNames(a, b)))
						.isEqualTo(-Integer.signum(CoacheeService.compareNames(b, a)));
			}
		}
	}

	@Test
	void 목록은_사람_수와_상관없이_쿼리_세_번이다() {
		for (int i = 0; i < 5; i++) {
			long cheer = active("응원" + i);
			plan(cheer, "COMPLETED", "2026-08-01", "2026-07-30T10:00:00+09:00");
			review(plan(cheer, "REVIEWED", "2026-10-20", "2026-10-18T10:00:00+09:00"), "2026-11-21T10:00:00+09:00");
			plan(active("진행" + i), "APPROVED", "2026-11-20", "2026-11-18T10:00:00+09:00");
			user("PENDING", "가입" + i, "2026-11-20T10:00:00+09:00");
		}
		// generate_statistics 설정을 켜지 않고 이 테스트 안에서만 통계를 켠다
		Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
		statistics.clear();
		statistics.setStatisticsEnabled(true);
		try {
			assertThat(service.list()).hasSize(15);
			assertThat(statistics.getPrepareStatementCount()).isEqualTo(3);
		}
		finally {
			statistics.setStatisticsEnabled(false);
		}
	}

	@Test
	void 실명_입력_전_지운_사용자_코치는_목록에_없다() {
		long me = active("민지");
		user("NAME_REQUIRED", null, null);
		jdbc.update("UPDATE users SET deleted_at = now() WHERE id = ?", active("지움"));
		jdbc.update("UPDATE users SET role = 'COACH' WHERE id = ?", active("코치"));

		assertThat(service.list()).extracting(CoacheeResponse::userId).containsExactly(me);
	}

	@Test
	void 피코칭자가_없으면_빈_목록이다() {
		assertThat(service.list()).isEmpty();
	}

	@Test
	void 상세는_끝나지_않은_최근_계획과_지난_계획을_나눈다() {
		long me = active("민지");
		long first = plan(me, "COMPLETED", "2026-08-01", "2026-07-30T10:00:00+09:00");
		long second = plan(me, "STOPPED", "2026-09-01", "2026-08-30T10:00:00+09:00");
		long current = plan(me, "APPROVED", "2026-11-20", "2026-11-18T10:00:00+09:00");

		CoacheeDetailResponse detail = service.get(me);
		assertThat(detail.user().id()).isEqualTo(me);
		assertThat(detail.user().realName()).isEqualTo("민지");
		assertThat(detail.currentPlan().id()).isEqualTo(current);
		assertThat(detail.currentPlan().dayNumber()).isEqualTo(5);
		assertThat(detail.pastPlans()).extracting(summary -> summary.id()).containsExactly(second, first);
	}

	@Test
	void 상세에서_최근_계획이_끝났으면_currentPlan은_null이다() {
		long me = active("민지");
		long done = plan(me, "COMPLETED", "2026-08-01", "2026-07-30T10:00:00+09:00");

		CoacheeDetailResponse detail = service.get(me);
		assertThat(detail.currentPlan()).isNull();
		assertThat(detail.pastPlans()).extracting(summary -> summary.id()).containsExactly(done);
	}

	@Test
	void 상세에서_지운_계획만_있으면_currentPlan은_null이고_pastPlans는_비어_있다() {
		long me = active("민지");
		jdbc.update("UPDATE plans SET deleted_at = now() WHERE id IN (?, ?)",
				plan(me, "COMPLETED", "2026-08-01", "2026-07-30T10:00:00+09:00"),
				plan(me, "APPROVED", "2026-11-20", "2026-11-18T10:00:00+09:00"));

		CoacheeDetailResponse detail = service.get(me);
		assertThat(detail.currentPlan()).isNull();
		assertThat(detail.pastPlans()).isEmpty();
	}

	@Test
	void 가입_대기_피코칭자도_상세를_본다() {
		long me = user("PENDING", "민지", "2026-11-20T10:00:00+09:00");

		CoacheeDetailResponse detail = service.get(me);
		assertThat(detail.currentPlan()).isNull();
		assertThat(detail.pastPlans()).isEmpty();
	}

	@Test
	void 없거나_지웠거나_실명_입력_전이거나_코치면_404다() {
		long nameRequired = user("NAME_REQUIRED", null, null);
		long deleted = active("지움");
		jdbc.update("UPDATE users SET deleted_at = now() WHERE id = ?", deleted);
		long coach = active("코치");
		jdbc.update("UPDATE users SET role = 'COACH' WHERE id = ?", coach);

		for (long id : new long[] { nameRequired, deleted, coach, coach + 1000 }) {
			assertThatThrownBy(() -> service.get(id)).isInstanceOf(BusinessException.class)
					.extracting(e -> ((BusinessException) e).getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
		}
	}

	private long active(String name) {
		return user("ACTIVE", name, "2026-11-01T10:00:00+09:00");
	}

	private long user(String status, String name, String nameCreatedAt) {
		return jdbc.queryForObject("""
				INSERT INTO users (role, status, real_name, name_created_at, provider, provider_user_id,
				    created_at, updated_at)
				VALUES ('COACHEE', ?, ?, ?, 'KAKAO', gen_random_uuid()::text, now(), now()) RETURNING id""",
				Long.class, status, name, nameCreatedAt == null ? null : OffsetDateTime.parse(nameCreatedAt));
	}

	/** 4주 계획. createdAt은 처음 제출과 마지막 제출 시각으로 쓴다. startDate가 있으면 종료일을 채운다. */
	private long plan(long userId, String status, String startDate, String createdAt) {
		LocalDate start = startDate == null ? null : LocalDate.parse(startDate);
		OffsetDateTime created = OffsetDateTime.parse(createdAt);
		return jdbc.queryForObject("""
				INSERT INTO plans (user_id, goal, duration_weeks, status, approved_at, start_date, end_date,
				    created_at, updated_at, submitted_at)
				VALUES (?, '목표', 4, ?, ?, ?, ?, ?, ?, ?) RETURNING id""", Long.class, userId, status,
				start == null ? null : created, start, start == null ? null : start.plusDays(27), created, created,
				created);
	}

	private void review(long planId, String createdAt) {
		OffsetDateTime created = OffsetDateTime.parse(createdAt);
		jdbc.update("""
				INSERT INTO reviews (plan_id, content, created_at, updated_at) VALUES (?, '복기', ?, ?)""", planId,
				created, created);
	}

}
