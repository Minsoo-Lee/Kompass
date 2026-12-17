package com.kompass.review.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.kompass.global.error.BusinessException;
import com.kompass.global.error.ErrorCode;
import com.kompass.plan.domain.PlanPhase;
import com.kompass.plan.dto.PlanResponse;
import com.kompass.review.dto.WriteCheerRequest;
import com.kompass.review.dto.WriteReviewRequest;
import com.kompass.support.IntegrationTest;

/** 복기와 응원글 쓰기를 서비스에서 시험한다. 오늘은 2026-11-24(한국)이고 계획은 2026-11-16에 끝났다. */
@IntegrationTest
class ReviewServiceTest {

	@MockitoBean
	private Clock clock;

	@Autowired
	private ReviewService service;

	@Autowired
	private JdbcTemplate jdbc;

	private long userId;

	private long planId;

	@BeforeEach
	void 시계를_고정한다() {
		Mockito.when(clock.getZone()).thenReturn(ZoneId.of("Asia/Seoul"));
		Mockito.when(clock.instant())
				.thenReturn(Instant.from(OffsetDateTime.parse("2026-11-24T09:30:00.123456789+09:00")));
		userId = jdbc.queryForObject("""
				INSERT INTO users (role, status, real_name, provider, provider_user_id, created_at, updated_at)
				VALUES ('COACHEE', 'ACTIVE', '김민지', 'KAKAO', gen_random_uuid()::text, now(), now()) RETURNING id""",
				Long.class);
		planId = jdbc.queryForObject("""
				INSERT INTO plans (user_id, goal, duration_weeks, status, approved_at, start_date, end_date,
				    created_at, updated_at, submitted_at)
				VALUES (?, '목표', 4, 'APPROVED', now(), '2026-10-20', '2026-11-16', now(), now(), now()) RETURNING id""",
				Long.class, userId);
	}

	@AfterEach
	void 사용자를_지운다() {
		jdbc.update("DELETE FROM users");
	}

	@Test
	void 복기를_저장하고_계획을_REVIEWED로_바꾼다() {
		PlanResponse plan = service.write(userId, planId, new WriteReviewRequest("복기"));

		assertThat(plan.phase()).isEqualTo(PlanPhase.CHEER_PENDING);
		assertThat(plan.review())
				.isEqualTo(new PlanResponse.Content("복기", OffsetDateTime.parse("2026-11-24T09:30:00.123456+09:00")));
		assertThat(jdbc.queryForObject("SELECT status FROM plans", String.class)).isEqualTo("REVIEWED");
		assertThat(jdbc.queryForObject("SELECT content FROM reviews WHERE plan_id = ?", String.class, planId))
				.isEqualTo("복기");
	}

	@Test
	void 동시에_내도_복기는_하나이고_나머지는_REVIEW_NOT_AVAILABLE이다() throws Exception {
		int threads = 4;
		CyclicBarrier barrier = new CyclicBarrier(threads);
		List<Future<PlanResponse>> results = new ArrayList<>();
		try (ExecutorService executor = Executors.newFixedThreadPool(threads)) {
			for (int i = 0; i < threads; i++) {
				String content = "동시 " + i;
				results.add(executor.submit(() -> {
					barrier.await(10, TimeUnit.SECONDS);
					return service.write(userId, planId, new WriteReviewRequest(content));
				}));
			}
			int created = 0;
			for (Future<PlanResponse> result : results) {
				try {
					result.get(30, TimeUnit.SECONDS);
					created++;
				}
				catch (ExecutionException e) {
					assertThat(e.getCause()).isInstanceOfSatisfying(BusinessException.class,
							error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.REVIEW_NOT_AVAILABLE));
				}
			}
			assertThat(created).isOne();
		}
		assertThat(jdbc.queryForObject("SELECT count(*) FROM reviews", Integer.class)).isOne();
	}

	@Test
	void 응원글을_저장하고_계획을_COMPLETED로_바꾼다() {
		service.write(userId, planId, new WriteReviewRequest("복기"));

		PlanResponse plan = service.cheer(planId, new WriteCheerRequest("응원"));

		assertThat(plan.phase()).isEqualTo(PlanPhase.COMPLETED);
		assertThat(plan.cheer())
				.isEqualTo(new PlanResponse.Content("응원", OffsetDateTime.parse("2026-11-24T09:30:00.123456+09:00")));
		assertThat(jdbc.queryForObject("SELECT status FROM plans", String.class)).isEqualTo("COMPLETED");
		assertThat(jdbc.queryForObject(
				"SELECT c.content FROM cheers c JOIN reviews r ON r.id = c.review_id WHERE r.plan_id = ?",
				String.class, planId)).isEqualTo("응원");
	}

	@Test
	void 복기_전에는_CHEER_NOT_AVAILABLE이다() {
		assertThatThrownBy(() -> service.cheer(planId, new WriteCheerRequest("응원")))
				.isInstanceOfSatisfying(BusinessException.class,
						error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.CHEER_NOT_AVAILABLE));
		assertThat(jdbc.queryForObject("SELECT count(*) FROM cheers", Integer.class)).isZero();
	}

	@Test
	void 동시에_내도_응원글은_하나이고_나머지는_CHEER_NOT_AVAILABLE이다() throws Exception {
		service.write(userId, planId, new WriteReviewRequest("복기"));
		int threads = 4;
		CyclicBarrier barrier = new CyclicBarrier(threads);
		List<Future<PlanResponse>> results = new ArrayList<>();
		try (ExecutorService executor = Executors.newFixedThreadPool(threads)) {
			for (int i = 0; i < threads; i++) {
				String content = "동시 " + i;
				results.add(executor.submit(() -> {
					barrier.await(10, TimeUnit.SECONDS);
					return service.cheer(planId, new WriteCheerRequest(content));
				}));
			}
			int created = 0;
			for (Future<PlanResponse> result : results) {
				try {
					result.get(30, TimeUnit.SECONDS);
					created++;
				}
				catch (ExecutionException e) {
					assertThat(e.getCause()).isInstanceOfSatisfying(BusinessException.class,
							error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.CHEER_NOT_AVAILABLE));
				}
			}
			assertThat(created).isOne();
		}
		assertThat(jdbc.queryForObject("SELECT count(*) FROM cheers", Integer.class)).isOne();
	}

}
