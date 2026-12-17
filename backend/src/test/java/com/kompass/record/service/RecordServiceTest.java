package com.kompass.record.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.kompass.global.error.BusinessException;
import com.kompass.global.error.ErrorCode;
import com.kompass.global.security.LoginUser;
import com.kompass.record.dto.RecordResponse;
import com.kompass.record.dto.SaveRecordRequest;
import com.kompass.support.IntegrationTest;
import com.kompass.user.domain.UserRole;
import com.kompass.user.domain.UserStatus;

import jakarta.persistence.EntityManagerFactory;

/** 하루 기록 저장과 조회를 서비스에서 시험한다. 오늘은 2026-11-24(한국)이다. */
@IntegrationTest
class RecordServiceTest {

	private static final LocalDate TODAY = LocalDate.parse("2026-11-24");

	@MockitoBean
	private Clock clock;

	@Autowired
	private RecordService service;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private EntityManagerFactory entityManagerFactory;

	private long userId;

	private long planId;

	private List<Long> tasks;

	@BeforeEach
	void 시계를_고정한다() {
		Mockito.when(clock.getZone()).thenReturn(ZoneId.of("Asia/Seoul"));
		setNow("2026-11-24T09:30:00.123456789+09:00");
		userId = jdbc.queryForObject("""
				INSERT INTO users (role, status, real_name, provider, provider_user_id, created_at, updated_at)
				VALUES ('COACHEE', 'ACTIVE', '김민지', 'KAKAO', gen_random_uuid()::text, now(), now()) RETURNING id""",
				Long.class);
		planId = jdbc.queryForObject("""
				INSERT INTO plans (user_id, goal, duration_weeks, status, approved_at, start_date, end_date,
				    created_at, updated_at, submitted_at)
				VALUES (?, '목표', 4, 'APPROVED', now(), '2026-11-20', '2026-12-17', now(), now(), now()) RETURNING id""",
				Long.class, userId);
		tasks = List.of(task(1), task(2));
	}

	@AfterEach
	void 사용자를_지운다() {
		jdbc.update("DELETE FROM users");
	}

	@Test
	void 처음_저장하면_기록과_점수를_한_번에_넣는다() {
		RecordResponse saved = service.save(userId, planId, TODAY, request(3, 4, "한마디"));

		assertThat(saved.updatedAt()).isEqualTo(OffsetDateTime.parse("2026-11-24T09:30:00.123456+09:00"));
		assertThat(jdbc.queryForObject("SELECT comment FROM daily_records WHERE plan_id = ?", String.class, planId))
				.isEqualTo("한마디");
		assertThat(jdbc.queryForList("SELECT score FROM task_scores ORDER BY plan_task_id", Integer.class))
				.containsExactly(3, 4);
	}

	@Test
	void 같은_내용으로_다시_저장해도_고친_시각이_바뀐다() {
		service.save(userId, planId, TODAY, request(3, 4, "한마디"));

		setNow("2026-11-24T21:00:00+09:00");
		RecordResponse again = service.save(userId, planId, TODAY, request(3, 4, "한마디"));

		OffsetDateTime later = OffsetDateTime.parse("2026-11-24T21:00:00+09:00");
		assertThat(again.updatedAt()).isEqualTo(later);
		assertThat(jdbc.queryForObject("SELECT updated_at FROM daily_records", OffsetDateTime.class))
				.isEqualTo(later);
		assertThat(jdbc.queryForObject("SELECT created_at FROM daily_records", OffsetDateTime.class))
				.isEqualTo(OffsetDateTime.parse("2026-11-24T09:30:00.123456+09:00"));
		assertThat(jdbc.queryForObject("SELECT count(*) FROM daily_records", Integer.class)).isOne();
		assertThat(jdbc.queryForObject("SELECT count(*) FROM task_scores", Integer.class)).isEqualTo(2);
	}

	@Test
	void 점수가_빠지면_아무것도_저장하지_않는다() {
		assertThatThrownBy(() -> service.save(userId, planId, TODAY,
				new SaveRecordRequest(List.of(new SaveRecordRequest.Score(tasks.get(0), 3)), "한마디")))
				.isInstanceOfSatisfying(BusinessException.class,
						e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.SCORES_INCOMPLETE));
		assertThat(jdbc.queryForObject("SELECT count(*) FROM daily_records", Integer.class)).isZero();
	}

	@Test
	void 같은_날짜를_동시에_저장해도_행은_하나이고_오류가_없다() throws Exception {
		int threads = 4;
		CyclicBarrier barrier = new CyclicBarrier(threads);
		ExecutorService executor = Executors.newFixedThreadPool(threads);
		try {
			List<Future<RecordResponse>> results = new ArrayList<>();
			for (int i = 0; i < threads; i++) {
				int score = i;
				results.add(executor.submit((Callable<RecordResponse>) () -> {
					barrier.await(10, TimeUnit.SECONDS);
					return service.save(userId, planId, TODAY, request(score, score, "동시 " + score));
				}));
			}
			for (Future<RecordResponse> result : results) {
				assertThat(result.get(30, TimeUnit.SECONDS)).isNotNull();
			}
		}
		finally {
			executor.shutdownNow();
		}
		assertThat(jdbc.queryForObject("SELECT count(*) FROM daily_records", Integer.class)).isOne();
		assertThat(jdbc.queryForObject("SELECT count(*) FROM task_scores", Integer.class)).isEqualTo(2);
	}

	@Test
	void 조회는_기록이_있는_날만_날짜순으로_준다() {
		service.save(userId, planId, TODAY, request(5, 6, "오늘"));
		service.save(userId, planId, TODAY.minusDays(1), request(1, 2, "어제"));

		List<RecordResponse> records = service.list(loginUser(), planId);

		assertThat(records).extracting(RecordResponse::date).containsExactly(TODAY.minusDays(1), TODAY);
		assertThat(records.getFirst().scores()).containsExactly(new RecordResponse.Score(tasks.get(0), 1),
				new RecordResponse.Score(tasks.get(1), 2));
		assertThat(records.getFirst().comment()).isEqualTo("어제");
	}

	@Test
	void 조회는_기록_수와_상관없이_쿼리_세_번이고_기록이_없으면_두_번이다() {
		assertThat(countQueries(() -> assertThat(service.list(loginUser(), planId)).isEmpty())).isEqualTo(2);

		service.save(userId, planId, TODAY, request(5, 6, "오늘"));
		service.save(userId, planId, TODAY.minusDays(1), request(1, 2, "어제"));
		// 계획, 기록, 점수
		assertThat(countQueries(() -> assertThat(service.list(loginUser(), planId)).hasSize(2))).isEqualTo(3);
	}

	@Test
	void 다른_피코칭자는_조회할_수_없다() {
		LoginUser other = new LoginUser(jdbc.queryForObject("""
				INSERT INTO users (role, status, real_name, provider, provider_user_id, created_at, updated_at)
				VALUES ('COACHEE', 'ACTIVE', '이서준', 'KAKAO', gen_random_uuid()::text, now(), now()) RETURNING id""",
				Long.class), UserRole.COACHEE, UserStatus.ACTIVE);

		assertThatThrownBy(() -> service.list(other, planId)).isInstanceOfSatisfying(BusinessException.class,
				e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND));
	}

	/** generate_statistics 설정을 켜지 않고 이 안에서만 통계를 켠다. */
	private long countQueries(Runnable action) {
		Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
		statistics.clear();
		statistics.setStatisticsEnabled(true);
		try {
			action.run();
			return statistics.getPrepareStatementCount();
		}
		finally {
			statistics.setStatisticsEnabled(false);
		}
	}

	private LoginUser loginUser() {
		return new LoginUser(userId, UserRole.COACHEE, UserStatus.ACTIVE);
	}

	private SaveRecordRequest request(int first, int second, String comment) {
		return new SaveRecordRequest(List.of(new SaveRecordRequest.Score(tasks.get(0), first),
				new SaveRecordRequest.Score(tasks.get(1), second)), comment);
	}

	private long task(int position) {
		return jdbc.queryForObject("""
				INSERT INTO plan_tasks (plan_id, position, title, created_at, updated_at)
				VALUES (?, ?, '할 일', now(), now()) RETURNING id""", Long.class, planId, position);
	}

	private void setNow(String now) {
		Mockito.when(clock.instant()).thenReturn(Instant.from(OffsetDateTime.parse(now)));
	}

}
