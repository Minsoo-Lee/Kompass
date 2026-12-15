package com.kompass.plan.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;

import com.kompass.global.error.BusinessException;
import com.kompass.global.error.ErrorCode;
import com.kompass.global.security.LoginUser;
import com.kompass.plan.domain.PlanPhase;
import com.kompass.plan.dto.CreatePlanRequest;
import com.kompass.plan.dto.PendingPlanResponse;
import com.kompass.plan.dto.PlanResponse;
import com.kompass.plan.dto.PlanSummaryResponse;
import com.kompass.plan.dto.RejectPlanRequest;
import com.kompass.plan.repository.PlanRepository;
import com.kompass.support.IntegrationTest;
import com.kompass.user.domain.UserRole;
import com.kompass.user.domain.UserStatus;
import com.kompass.user.repository.UserRepository;

/** 계획 작성과 조회, 승인, 반려, 재제출, 계획 응답 만들기를 시험한다. */
@IntegrationTest
class PlanServiceTest {

	private static final String NOW = "2026-12-07T21:30:00.123456+09:00";

	@MockitoBean
	private Clock clock;

	@Autowired
	private PlanService service;

	@Autowired
	private PlanResponseAssembler assembler;

	@Autowired
	private PlanRepository planRepository;

	@MockitoSpyBean
	private UserRepository userRepository;

	@Autowired
	private TransactionTemplate transaction;

	@Autowired
	private JdbcTemplate jdbc;

	@BeforeEach
	void 시계를_고정한다() {
		Mockito.when(clock.getZone()).thenReturn(ZoneId.of("Asia/Seoul"));
		setNow(NOW);
	}

	@AfterEach
	void 사용자를_지운다() {
		jdbc.update("DELETE FROM users");
	}

	@Test
	void 승인_대기_계획과_할_일을_적은_순서대로_저장한다() {
		long userId = coachee();

		PlanResponse plan = service.create(userId,
				new CreatePlanRequest("  매일 30분 걸어서 체력을 기른다 ", 4, List.of("30분 걷기", " 물 2L 마시기　")));

		assertThat(plan.id()).isNotNull();
		assertThat(plan.goal()).isEqualTo("매일 30분 걸어서 체력을 기른다");
		assertThat(plan.durationWeeks()).isEqualTo(4);
		assertThat(plan.totalDays()).isEqualTo(28);
		assertThat(plan.phase()).isEqualTo(PlanPhase.PENDING);
		assertThat(plan.startDate()).isNull();
		assertThat(plan.endDate()).isNull();
		assertThat(plan.dayNumber()).isNull();
		assertThat(plan.recordedDays()).isZero();
		assertThat(plan.tasks()).extracting(PlanResponse.Task::position, PlanResponse.Task::title)
				.containsExactly(tuple(1, "30분 걷기"),
						tuple(2, "물 2L 마시기"));
		assertThat(plan.tasks()).allSatisfy(task -> assertThat(task.id()).isNotNull());
		assertThat(plan.rejections()).isEmpty();
		assertThat(plan.review()).isNull();
		assertThat(plan.cheer()).isNull();
		assertThat(plan.approvedAt()).isNull();
		assertThat(plan.stoppedAt()).isNull();
		assertThat(plan.createdAt()).isEqualTo(NOW);

		assertThat(jdbc.queryForMap("SELECT user_id, goal, duration_weeks, status FROM plans WHERE id = ?", plan.id()))
				.containsEntry("user_id", userId)
				.containsEntry("goal", "매일 30분 걸어서 체력을 기른다")
				.containsEntry("duration_weeks", 4)
				.containsEntry("status", "PENDING");
		assertThat(jdbc.queryForList("SELECT title FROM plan_tasks WHERE plan_id = ? ORDER BY position", String.class,
				plan.id())).containsExactly("30분 걷기", "물 2L 마시기");
		assertThat(jdbc.queryForObject("SELECT submitted_at FROM plans WHERE id = ?", OffsetDateTime.class, plan.id()))
				.isEqualTo(NOW);
	}

	@ParameterizedTest
	@ValueSource(strings = { "PENDING", "REJECTED", "APPROVED", "REVIEWED" })
	void 끝나지_않은_계획이_있으면_PLAN_ALREADY_EXISTS다(String status) {
		long userId = coachee();
		plan(userId, status, null);

		assertThatThrownBy(() -> service.create(userId, request()))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode").isEqualTo(ErrorCode.PLAN_ALREADY_EXISTS);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM plans", Integer.class)).isOne();
	}

	@Test
	void 복기_대기_계획도_끝나지_않은_계획이다() {
		long userId = coachee();
		// 종료일이 지난 APPROVED: phase REVIEW_PENDING
		plan(userId, "APPROVED", LocalDate.parse("2026-11-01"));

		assertThatThrownBy(() -> service.create(userId, request()))
				.extracting("errorCode").isEqualTo(ErrorCode.PLAN_ALREADY_EXISTS);
	}

	@ParameterizedTest
	@ValueSource(strings = { "COMPLETED", "STOPPED" })
	void 지난_계획이_끝났으면_새_계획을_쓸_수_있다(String status) {
		long userId = coachee();
		plan(userId, status, null);

		assertThat(service.create(userId, request()).phase()).isEqualTo(PlanPhase.PENDING);
	}

	@Test
	void 지운_계획과_다른_사람의_계획은_막지_않는다() {
		long userId = coachee();
		long deleted = plan(userId, "PENDING", null);
		jdbc.update("UPDATE plans SET deleted_at = now() WHERE id = ?", deleted);
		plan(coachee(), "PENDING", null);

		assertThat(service.create(userId, request()).phase()).isEqualTo(PlanPhase.PENDING);
	}

	@Test
	void 지워진_사용자면_UNAUTHORIZED다() {
		long userId = coachee();
		jdbc.update("DELETE FROM users WHERE id = ?", userId);

		assertThatThrownBy(() -> service.create(userId, request()))
				.extracting("errorCode").isEqualTo(ErrorCode.UNAUTHORIZED);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM plans", Integer.class)).isZero();
	}

	@Test
	void 같은_사람이_동시에_내면_하나만_만들어진다() throws Exception {
		long userId = coachee();
		int threads = 4;
		CyclicBarrier barrier = new CyclicBarrier(threads);
		ExecutorService executor = Executors.newFixedThreadPool(threads);
		try {
			List<Future<ErrorCode>> results = new ArrayList<>();
			for (int i = 0; i < threads; i++) {
				results.add(executor.submit((Callable<ErrorCode>) () -> {
					barrier.await(10, TimeUnit.SECONDS);
					try {
						service.create(userId, request());
						return null;
					}
					catch (BusinessException e) {
						return e.getErrorCode();
					}
				}));
			}
			List<ErrorCode> codes = new ArrayList<>();
			for (Future<ErrorCode> result : results) {
				codes.add(result.get(30, TimeUnit.SECONDS));
			}
			assertThat(codes).containsOnlyOnce((ErrorCode) null);
			assertThat(codes).filteredOn(code -> code != null).containsOnly(ErrorCode.PLAN_ALREADY_EXISTS);
		}
		finally {
			executor.shutdownNow();
		}
		assertThat(jdbc.queryForObject("SELECT count(*) FROM plans", Integer.class)).isOne();
	}

	@Test
	void 계획_쓰기_잠금은_토큰_처리의_삭제_방지_잠금을_막지_않는다() throws Exception {
		long userId = coachee();
		CountDownLatch locked = new CountDownLatch(1);
		CountDownLatch release = new CountDownLatch(1);
		ExecutorService executor = Executors.newSingleThreadExecutor();
		try {
			Future<?> holder = executor.submit(() -> transaction.executeWithoutResult(status -> {
				userRepository.lockForPlanWrite(userId).orElseThrow();
				locked.countDown();
				await(release);
			}));
			assertThat(locked.await(10, TimeUnit.SECONDS)).isTrue();

			// 막히면 기다리지 않고 바로 오류가 나도록 lock_timeout을 짧게 둔다
			Long found = transaction.execute(status -> {
				jdbc.execute("SET LOCAL lock_timeout = '2s'");
				return userRepository.lockAgainstDelete(userId).orElseThrow();
			});

			assertThat(found).isEqualTo(userId);
			release.countDown();
			holder.get(10, TimeUnit.SECONDS);
		}
		finally {
			release.countDown();
			executor.shutdownNow();
		}
	}

	@Test
	void 탈퇴하면_계획과_할_일과_반려_이력이_함께_지워진다() {
		long userId = coachee();
		long planId = service.create(userId, request()).id();
		rejection(planId, "구체적으로", "2026-12-07T22:00:00+09:00");

		jdbc.update("DELETE FROM users WHERE id = ?", userId);

		assertThat(jdbc.queryForObject("SELECT count(*) FROM plans", Integer.class)).isZero();
		assertThat(jdbc.queryForObject("SELECT count(*) FROM plan_tasks", Integer.class)).isZero();
		assertThat(jdbc.queryForObject("SELECT count(*) FROM plan_rejections", Integer.class)).isZero();
	}

	// 4주 계획: 11월 26일 시작, 12월 23일 종료
	@ParameterizedTest(name = "{0} -> {1}, {2}째 날")
	@CsvSource({
			"2026-11-25T23:59:59+09:00,APPROVED,",
			"2026-11-26T00:00:00+09:00,IN_PROGRESS,1",
			"2026-12-07T21:30:00+09:00,IN_PROGRESS,12",
			"2026-12-23T23:59:59+09:00,IN_PROGRESS,28",
			"2026-12-24T00:00:00+09:00,REVIEW_PENDING," })
	void 승인된_계획은_오늘에_따라_단계와_몇째_날이_바뀐다(String now, PlanPhase phase, Integer dayNumber) {
		long planId = plan(coachee(), "APPROVED", LocalDate.parse("2026-11-26"));
		setNow(now);

		PlanResponse plan = assemble(planId);

		assertThat(plan.phase()).isEqualTo(phase);
		assertThat(plan.dayNumber()).isEqualTo(dayNumber);
		assertThat(plan.startDate()).isEqualTo("2026-11-26");
		assertThat(plan.endDate()).isEqualTo("2026-12-23");
		assertThat(plan.approvedAt()).isEqualTo("2026-11-25T19:00:00+09:00");
	}

	@Test
	void 반려_이력은_최근_것이_먼저고_지운_것은_빠진다() {
		long planId = plan(coachee(), "REJECTED", null);
		rejection(planId, "첫 반려", "2026-12-01T10:00:00+09:00");
		rejection(planId, "두 번째 반려", "2026-12-03T10:00:00+09:00");
		long deleted = rejection(planId, "지운 반려", "2026-12-05T10:00:00+09:00");
		jdbc.update("UPDATE plan_rejections SET deleted_at = now() WHERE id = ?", deleted);

		assertThat(assemble(planId).rejections()).extracting(PlanResponse.Rejection::reason)
				.containsExactly("두 번째 반려", "첫 반려");
	}

	@ParameterizedTest
	@CsvSource({ "12,84", "20,140" })
	void 전체_날_수는_주_곱하기_7이다(int weeks, int totalDays) {
		assertThat(service.create(coachee(), new CreatePlanRequest("목표", weeks, List.of("할 일"))).totalDays())
				.isEqualTo(totalDays);
	}

	@Test
	void current는_만든_시각이_같으면_ID가_큰_것을_준다() {
		long userId = coachee();
		long first = plan(userId, "COMPLETED", LocalDate.parse("2026-10-01"));
		long second = plan(userId, "STOPPED", LocalDate.parse("2026-10-01"));
		jdbc.update("UPDATE plans SET created_at = '2026-09-29T10:00:00+09:00'");

		assertThat(service.current(userId).plan().id()).isEqualTo(Math.max(first, second));
		assertThat(service.current(userId).todayRecorded()).isFalse();
	}

	@Test
	void current는_계획이_없으면_null과_false다() {
		assertThat(service.current(coachee())).satisfies(current -> {
			assertThat(current.plan()).isNull();
			assertThat(current.todayRecorded()).isFalse();
		});
	}

	@Test
	void 지난_계획은_완료와_중단만_최근_순으로_준다() {
		long userId = coachee();
		long completed = plan(userId, "COMPLETED", LocalDate.parse("2026-06-01"));
		jdbc.update("UPDATE plans SET created_at = '2026-05-29T10:00:00+09:00' WHERE id = ?", completed);
		long stopped = plan(userId, "STOPPED", LocalDate.parse("2026-08-01"));
		plan(userId, "REVIEWED", LocalDate.parse("2026-10-01"));
		plan(coachee(), "COMPLETED", LocalDate.parse("2026-07-01"));

		assertThat(service.history(userId))
				.extracting(PlanSummaryResponse::id, PlanSummaryResponse::phase, PlanSummaryResponse::startDate,
						PlanSummaryResponse::endDate, PlanSummaryResponse::recordedDays)
				.containsExactly(
						tuple(stopped, PlanPhase.STOPPED, LocalDate.parse("2026-08-01"),
								LocalDate.parse("2026-08-28"), 0),
						tuple(completed, PlanPhase.COMPLETED, LocalDate.parse("2026-06-01"),
								LocalDate.parse("2026-06-28"), 0));
	}

	@Test
	void 계획_하나는_본인과_코치만_보고_남과_지운_계획은_NOT_FOUND다() {
		long owner = coachee();
		long planId = plan(owner, "PENDING", null);
		LoginUser coach = new LoginUser(owner + 1000, UserRole.COACH, UserStatus.ACTIVE);

		assertThat(service.get(new LoginUser(owner, UserRole.COACHEE, UserStatus.ACTIVE), planId).id())
				.isEqualTo(planId);
		assertThat(service.get(coach, planId).id()).isEqualTo(planId);
		assertThatThrownBy(() -> service.get(new LoginUser(coachee(), UserRole.COACHEE, UserStatus.ACTIVE), planId))
				.extracting("errorCode").isEqualTo(ErrorCode.NOT_FOUND);

		jdbc.update("UPDATE plans SET deleted_at = now() WHERE id = ?", planId);
		assertThatThrownBy(() -> service.get(coach, planId))
				.extracting("errorCode").isEqualTo(ErrorCode.NOT_FOUND);
	}

	@Test
	void 승인_대기_목록은_마지막_제출이_이른_순이고_할_일과_재제출_여부를_준다() {
		long first = coachee();
		long second = coachee();
		long late = plan(first, "PENDING", null);
		long early = plan(second, "PENDING", null);
		long sameTimeA = plan(coachee(), "PENDING", null);
		long sameTimeB = plan(coachee(), "PENDING", null);
		jdbc.update("UPDATE plans SET submitted_at = '2026-12-07T10:00:00+09:00' WHERE id = ?", late);
		jdbc.update("UPDATE plans SET submitted_at = '2026-12-06T10:00:00+09:00' WHERE id = ?", early);
		jdbc.update("UPDATE plans SET submitted_at = '2026-12-08T10:00:00+09:00' WHERE id IN (?, ?)", sameTimeA,
				sameTimeB);
		task(late, 2, "물 마시기");
		task(late, 1, "걷기");
		long deletedTask = task(late, 3, "지운 할 일");
		jdbc.update("UPDATE plan_tasks SET deleted_at = now() WHERE id = ?", deletedTask);
		rejection(late, "더 구체적으로", "2026-12-05T10:00:00+09:00");
		long deletedRejection = rejection(early, "지운 반려", "2026-12-05T10:00:00+09:00");
		jdbc.update("UPDATE plan_rejections SET deleted_at = now() WHERE id = ?", deletedRejection);

		List<PendingPlanResponse> pending = service.pending();

		assertThat(pending).extracting(PendingPlanResponse::planId).containsExactly(early, late, sameTimeA, sameTimeB);
		PendingPlanResponse item = pending.get(1);
		assertThat(item.userId()).isEqualTo(first);
		assertThat(item.realName()).isEqualTo("김민지");
		assertThat(item.goal()).isEqualTo("목표");
		assertThat(item.durationWeeks()).isEqualTo(4);
		assertThat(item.tasks()).extracting(PlanResponse.Task::position, PlanResponse.Task::title)
				.containsExactly(tuple(1, "걷기"), tuple(2, "물 마시기"));
		assertThat(item.submittedAt()).isEqualTo(OffsetDateTime.parse("2026-12-07T10:00:00+09:00"));
		assertThat(item.resubmitted()).isTrue();
		assertThat(pending.get(0).resubmitted()).isFalse();
		assertThat(pending.get(0).tasks()).isEmpty();
	}

	@Test
	void 승인_대기_목록에는_다른_상태와_지운_계획이_없다() {
		long userId = coachee();
		for (String status : List.of("REJECTED", "STOPPED", "COMPLETED")) {
			plan(userId, status, status.equals("REJECTED") ? null : LocalDate.parse("2026-10-01"));
		}
		plan(userId, "APPROVED", LocalDate.parse("2026-12-08"));
		plan(userId, "REVIEWED", LocalDate.parse("2026-10-01"));
		long deleted = plan(coachee(), "PENDING", null);
		jdbc.update("UPDATE plans SET deleted_at = now() WHERE id = ?", deleted);

		assertThat(service.pending()).isEmpty();
	}

	@Test
	void 승인_대기_목록을_읽는_사이에_사용자가_지워지면_그_계획은_뺀다() {
		long stays = coachee();
		long stayPlan = plan(stays, "PENDING", null);
		plan(coachee(), "PENDING", null);
		// 계획을 읽은 뒤 사용자 행이 지워진 경우: 사용자 조회에서 한 명만 돌아온다
		Mockito.doReturn(List.of(userRepository.findById(stays).orElseThrow()))
				.when(userRepository).findAllById(any());

		assertThat(service.pending()).extracting(PendingPlanResponse::planId).containsExactly(stayPlan);
	}

	@ParameterizedTest
	@CsvSource({ "4, 2026-12-23", "12, 2027-02-17", "20, 2027-04-14" })
	void 승인하면_다음_날_시작하고_주_수만큼_이어진다(int weeks, String endDate) {
		setNow("2026-11-25T23:59:59.123456+09:00");
		long planId = plan(coachee(), "PENDING", null);
		jdbc.update("UPDATE plans SET duration_weeks = ? WHERE id = ?", weeks, planId);

		PlanResponse plan = service.approve(planId);

		assertThat(plan.phase()).isEqualTo(PlanPhase.APPROVED);
		assertThat(plan.startDate()).isEqualTo(LocalDate.parse("2026-11-26"));
		assertThat(plan.endDate()).isEqualTo(LocalDate.parse(endDate));
		assertThat(jdbc.queryForMap("SELECT status, start_date, end_date FROM plans WHERE id = ?", planId))
				.containsEntry("status", "APPROVED")
				.containsEntry("start_date", java.sql.Date.valueOf("2026-11-26"))
				.containsEntry("end_date", java.sql.Date.valueOf(endDate));
		assertThat(jdbc.queryForObject("SELECT approved_at FROM plans WHERE id = ?", OffsetDateTime.class, planId))
				.isEqualTo(OffsetDateTime.parse("2026-11-25T23:59:59.123456+09:00"));
	}

	@Test
	void 자정_직후에_승인하면_그날_다음_날_시작한다() {
		// 한국 11월 26일 0시 30분은 UTC로 11월 25일이다. 한국 날짜 기준이어야 한다
		setNow("2026-11-26T00:30:00+09:00");
		long planId = plan(coachee(), "PENDING", null);

		assertThat(service.approve(planId).startDate()).isEqualTo(LocalDate.parse("2026-11-27"));
	}

	@ParameterizedTest
	@CsvSource({ "REJECTED", "APPROVED", "STOPPED", "REVIEWED", "COMPLETED" })
	void 승인_대기가_아니면_PLAN_NOT_PENDING이고_그대로다(String status) {
		LocalDate start = status.equals("REJECTED") ? null : LocalDate.parse("2026-11-01");
		long planId = plan(coachee(), status, start);

		assertThatThrownBy(() -> service.approve(planId))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode").isEqualTo(ErrorCode.PLAN_NOT_PENDING);
		assertThat(jdbc.queryForObject("SELECT status FROM plans WHERE id = ?", String.class, planId))
				.isEqualTo(status);
	}

	@Test
	void 없거나_지운_계획을_승인하면_NOT_FOUND다() {
		long planId = plan(coachee(), "PENDING", null);
		jdbc.update("UPDATE plans SET deleted_at = now() WHERE id = ?", planId);

		assertThatThrownBy(() -> service.approve(planId))
				.extracting("errorCode").isEqualTo(ErrorCode.NOT_FOUND);
		assertThatThrownBy(() -> service.approve(planId + 1000))
				.extracting("errorCode").isEqualTo(ErrorCode.NOT_FOUND);
		assertThat(jdbc.queryForObject("SELECT status FROM plans WHERE id = ?", String.class, planId))
				.isEqualTo("PENDING");
	}

	@Test
	void 같은_계획을_동시에_승인하면_하나만_된다() throws Exception {
		long planId = plan(coachee(), "PENDING", null);
		int threads = 4;
		CyclicBarrier barrier = new CyclicBarrier(threads);
		ExecutorService executor = Executors.newFixedThreadPool(threads);
		try {
			List<Future<ErrorCode>> results = new ArrayList<>();
			for (int i = 0; i < threads; i++) {
				results.add(executor.submit((Callable<ErrorCode>) () -> {
					barrier.await(10, TimeUnit.SECONDS);
					try {
						service.approve(planId);
						return null;
					}
					catch (BusinessException e) {
						return e.getErrorCode();
					}
				}));
			}
			List<ErrorCode> codes = new ArrayList<>();
			for (Future<ErrorCode> result : results) {
				codes.add(result.get(30, TimeUnit.SECONDS));
			}
			assertThat(codes).containsOnlyOnce((ErrorCode) null);
			assertThat(codes).filteredOn(code -> code != null).containsOnly(ErrorCode.PLAN_NOT_PENDING);
		}
		finally {
			executor.shutdownNow();
		}
	}

	@Test
	void 승인_잠금은_다른_사람이_계획을_잡고_있으면_기다렸다가_바뀐_상태를_본다() throws Exception {
		long planId = plan(coachee(), "PENDING", null);
		CountDownLatch locked = new CountDownLatch(1);
		CountDownLatch release = new CountDownLatch(1);
		ExecutorService executor = Executors.newSingleThreadExecutor();
		try {
			// 반려나 재제출처럼 다른 트랜잭션이 계획 행을 잡고 상태를 바꾸는 중
			Future<?> holder = executor.submit(() -> transaction.executeWithoutResult(status -> {
				planRepository.lockById(planId).orElseThrow();
				jdbc.update("UPDATE plans SET status = 'REJECTED' WHERE id = ?", planId);
				locked.countDown();
				await(release);
			}));
			assertThat(locked.await(10, TimeUnit.SECONDS)).isTrue();
			ExecutorService approver = Executors.newSingleThreadExecutor();
			try {
				Future<ErrorCode> approving = approver.submit(() -> {
					try {
						service.approve(planId);
						return null;
					}
					catch (BusinessException e) {
						return e.getErrorCode();
					}
				});
				Thread.sleep(300);
				assertThat(approving).isNotDone();
				release.countDown();
				holder.get(10, TimeUnit.SECONDS);
				assertThat(approving.get(10, TimeUnit.SECONDS)).isEqualTo(ErrorCode.PLAN_NOT_PENDING);
			}
			finally {
				approver.shutdownNow();
			}
		}
		finally {
			release.countDown();
			executor.shutdownNow();
		}
		assertThat(jdbc.queryForObject("SELECT status FROM plans WHERE id = ?", String.class, planId))
				.isEqualTo("REJECTED");
	}

	@Test
	void 반려하면_상태가_바뀌고_사유가_이력에_쌓인다() {
		long planId = plan(coachee(), "PENDING", null);

		PlanResponse plan = service.reject(planId, new RejectPlanRequest("다시 적어 주세요"));

		assertThat(plan.phase()).isEqualTo(PlanPhase.REJECTED);
		assertThat(plan.rejections()).extracting(PlanResponse.Rejection::reason, PlanResponse.Rejection::createdAt)
				.containsExactly(tuple("다시 적어 주세요", OffsetDateTime.parse("2026-12-07T21:30:00.123456+09:00")));
	}

	@ParameterizedTest
	@CsvSource({ "REJECTED", "APPROVED", "STOPPED", "REVIEWED", "COMPLETED" })
	void 승인_대기가_아니면_반려도_PLAN_NOT_PENDING이고_그대로다(String status) {
		LocalDate start = status.equals("REJECTED") ? null : LocalDate.parse("2026-11-01");
		long planId = plan(coachee(), status, start);

		assertThatThrownBy(() -> service.reject(planId, new RejectPlanRequest("사유")))
				.extracting("errorCode").isEqualTo(ErrorCode.PLAN_NOT_PENDING);
		assertThat(jdbc.queryForObject("SELECT status FROM plans WHERE id = ?", String.class, planId))
				.isEqualTo(status);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM plan_rejections", Integer.class)).isZero();
	}

	@Test
	void 없거나_지운_계획을_반려하면_NOT_FOUND다() {
		long planId = plan(coachee(), "PENDING", null);
		jdbc.update("UPDATE plans SET deleted_at = now() WHERE id = ?", planId);

		assertThatThrownBy(() -> service.reject(planId, new RejectPlanRequest("사유")))
				.extracting("errorCode").isEqualTo(ErrorCode.NOT_FOUND);
		assertThatThrownBy(() -> service.reject(planId + 1000, new RejectPlanRequest("사유")))
				.extracting("errorCode").isEqualTo(ErrorCode.NOT_FOUND);
	}

	@Test
	void 재제출하면_예전_할_일은_지운_표시로_남고_새_할_일이_1부터_저장된다() {
		long userId = coachee();
		long planId = plan(userId, "REJECTED", null);
		long first = task(planId, 1, "예전 1");
		task(planId, 2, "예전 2");
		rejection(planId, "반려", "2026-12-06T10:00:00+09:00");

		PlanResponse plan = service.resubmit(userId, planId,
				new CreatePlanRequest("새 목표", 20, List.of("새 1", "새 2")));

		assertThat(plan.phase()).isEqualTo(PlanPhase.PENDING);
		assertThat(plan.goal()).isEqualTo("새 목표");
		assertThat(plan.durationWeeks()).isEqualTo(20);
		assertThat(plan.tasks()).extracting(PlanResponse.Task::position, PlanResponse.Task::title)
				.containsExactly(tuple(1, "새 1"), tuple(2, "새 2"));
		assertThat(plan.rejections()).extracting(PlanResponse.Rejection::reason).containsExactly("반려");
		assertThat(jdbc.queryForObject("SELECT deleted_at FROM plan_tasks WHERE id = ?", OffsetDateTime.class, first))
				.isEqualTo(OffsetDateTime.parse(NOW));
		assertThat(jdbc.queryForObject("SELECT submitted_at FROM plans WHERE id = ?", OffsetDateTime.class, planId))
				.isEqualTo(OffsetDateTime.parse(NOW));
	}

	@ParameterizedTest
	@CsvSource({ "PENDING", "APPROVED", "STOPPED", "REVIEWED", "COMPLETED" })
	void 반려된_계획이_아니면_PLAN_NOT_REJECTED이고_할_일도_그대로다(String status) {
		long userId = coachee();
		LocalDate start = status.equals("PENDING") ? null : LocalDate.parse("2026-11-01");
		long planId = plan(userId, status, start);
		task(planId, 1, "예전 1");

		assertThatThrownBy(() -> service.resubmit(userId, planId, request()))
				.extracting("errorCode").isEqualTo(ErrorCode.PLAN_NOT_REJECTED);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM plan_tasks WHERE deleted_at IS NULL", Integer.class))
				.isEqualTo(1);
	}

	@Test
	void 남의_계획을_재제출하면_NOT_FOUND이고_그대로다() {
		long planId = plan(coachee(), "REJECTED", null);
		task(planId, 1, "예전 1");

		assertThatThrownBy(() -> service.resubmit(coachee(), planId, request()))
				.extracting("errorCode").isEqualTo(ErrorCode.NOT_FOUND);
		assertThat(jdbc.queryForObject("SELECT status FROM plans WHERE id = ?", String.class, planId))
				.isEqualTo("REJECTED");
		assertThat(jdbc.queryForObject("SELECT count(*) FROM plan_tasks WHERE deleted_at IS NULL", Integer.class))
				.isEqualTo(1);
	}

	// 4주 계획: 11월 26일 시작, 12월 23일 종료. 시작일 당일과 종료일 당일도 진행 중이다
	@ParameterizedTest
	@CsvSource({ "2026-11-26T00:00:00+09:00", "2026-12-07T21:30:00.123456+09:00", "2026-12-23T23:59:59+09:00" })
	void 진행_중이면_중단되고_중단_시각이_남는다(String now) {
		setNow(now);
		long userId = coachee();
		long planId = plan(userId, "APPROVED", LocalDate.parse("2026-11-26"));

		PlanResponse plan = service.stop(userId, planId);

		assertThat(plan.phase()).isEqualTo(PlanPhase.STOPPED);
		assertThat(plan.stoppedAt()).isEqualTo(OffsetDateTime.parse(now));
		assertThat(plan.dayNumber()).isNull();
		assertThat(jdbc.queryForObject("SELECT status FROM plans WHERE id = ?", String.class, planId))
				.isEqualTo("STOPPED");
		assertThat(jdbc.queryForObject("SELECT stopped_at FROM plans WHERE id = ?", OffsetDateTime.class, planId))
				.isEqualTo(OffsetDateTime.parse(now));
	}

	@Test
	void 중단하면_새_계획을_쓸_수_있다() {
		long userId = coachee();
		long planId = plan(userId, "APPROVED", LocalDate.parse("2026-11-26"));
		service.stop(userId, planId);

		assertThat(service.create(userId, request()).phase()).isEqualTo(PlanPhase.PENDING);
	}

	// 시작 전날(내일 시작), 종료 다음 날(복기 대기), 진행 중이 아닌 상태
	@ParameterizedTest
	@CsvSource({ "APPROVED,2026-12-08", "APPROVED,2026-11-09", "PENDING,", "REJECTED,", "STOPPED,2026-11-26",
			"REVIEWED,2026-11-01", "COMPLETED,2026-11-01" })
	void 진행_중이_아니면_PLAN_NOT_STOPPABLE이고_그대로다(String status, LocalDate startDate) {
		long userId = coachee();
		long planId = plan(userId, status, startDate);

		assertThatThrownBy(() -> service.stop(userId, planId))
				.extracting("errorCode").isEqualTo(ErrorCode.PLAN_NOT_STOPPABLE);
		assertThat(jdbc.queryForMap("SELECT status, stopped_at FROM plans WHERE id = ?", planId))
				.containsEntry("status", status)
				.containsEntry("stopped_at", null);
	}

	@Test
	void 남의_계획이나_없거나_지운_계획을_중단하면_NOT_FOUND이고_그대로다() {
		long me = coachee();
		long others = plan(coachee(), "APPROVED", LocalDate.parse("2026-11-26"));
		long deleted = plan(me, "APPROVED", LocalDate.parse("2026-11-26"));
		jdbc.update("UPDATE plans SET deleted_at = now() WHERE id = ?", deleted);

		for (long planId : new long[] { others, deleted, others + 1000 }) {
			assertThatThrownBy(() -> service.stop(me, planId))
					.extracting("errorCode").isEqualTo(ErrorCode.NOT_FOUND);
		}
		assertThat(jdbc.queryForList("SELECT status FROM plans", String.class)).containsOnly("APPROVED");
	}

	private static void await(CountDownLatch latch) {
		try {
			latch.await(10, TimeUnit.SECONDS);
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private PlanResponse assemble(long planId) {
		return transaction.execute(status -> assembler.assemble(planRepository.findById(planId).orElseThrow()));
	}

	private static CreatePlanRequest request() {
		return new CreatePlanRequest("매일 30분 걷기", 4, List.of("30분 걷기"));
	}

	private void setNow(String now) {
		Mockito.when(clock.instant()).thenReturn(OffsetDateTime.parse(now).toInstant());
	}

	private long coachee() {
		return jdbc.queryForObject("""
				INSERT INTO users (role, status, real_name, provider, provider_user_id, approved_at, created_at, updated_at)
				VALUES ('COACHEE', 'ACTIVE', '김민지', 'KAKAO', gen_random_uuid()::text, now(), now(), now())
				RETURNING id""", Long.class);
	}

	/** startDate가 있으면 4주 계획의 날짜와 승인 시각(시작 전날 19시)을 채운다. */
	private long plan(long userId, String status, LocalDate startDate) {
		return jdbc.queryForObject("""
				INSERT INTO plans (user_id, goal, duration_weeks, status, approved_at, start_date, end_date,
				    created_at, updated_at, submitted_at)
				VALUES (?, '목표', 4, ?, ?, ?, ?, now(), now(), now()) RETURNING id""", Long.class, userId, status,
				startDate == null ? null : startDate.minusDays(1).atTime(19, 0).atOffset(ZoneOffset.ofHours(9)),
				startDate, startDate == null ? null : startDate.plusDays(27));
	}

	private long task(long planId, int position, String title) {
		return jdbc.queryForObject("""
				INSERT INTO plan_tasks (plan_id, position, title, created_at, updated_at)
				VALUES (?, ?, ?, now(), now()) RETURNING id""", Long.class, planId, position, title);
	}

	private long rejection(long planId, String reason, String createdAt) {
		OffsetDateTime at = OffsetDateTime.parse(createdAt);
		return jdbc.queryForObject("""
				INSERT INTO plan_rejections (plan_id, reason, created_at, updated_at)
				VALUES (?, ?, ?, ?) RETURNING id""", Long.class, planId, reason, at, at);
	}

}
