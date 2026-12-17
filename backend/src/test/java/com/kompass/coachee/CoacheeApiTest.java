package com.kompass.coachee;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.kompass.global.error.ErrorCode;
import com.kompass.global.security.AccessTokenProvider;
import com.kompass.support.IntegrationTest;

/** 코치의 피코칭자 목록과 상세 API를 실제 토큰으로 시험한다. 오늘은 2026-11-24(한국)이다. */
@IntegrationTest
class CoacheeApiTest {

	@MockitoBean
	private Clock clock;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private AccessTokenProvider accessTokenProvider;

	private long coach;

	@BeforeEach
	void 시계를_고정한다() {
		Mockito.when(clock.getZone()).thenReturn(ZoneId.of("Asia/Seoul"));
		Mockito.when(clock.instant()).thenReturn(Instant.from(OffsetDateTime.parse("2026-11-24T09:30:00+09:00")));
		coach = user("COACH", "ACTIVE", "코치");
	}

	@AfterEach
	void 사용자를_지운다() {
		jdbc.update("DELETE FROM users");
	}

	@Test
	void 목록은_9장_필드를_준다() throws Exception {
		long progress = user("COACHEE", "ACTIVE", "김민지");
		long planId = plan(progress, "APPROVED", "2026-11-20");
		long signup = user("COACHEE", "PENDING", "박서준");
		user("COACHEE", "NAME_REQUIRED", null);

		read(coach, "/api/coach/coachees")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[0].userId").value(signup))
				.andExpect(jsonPath("$[0].realName").value("박서준"))
				.andExpect(jsonPath("$[0].badge").value("SIGNUP_PENDING"))
				.andExpect(jsonPath("$[0].currentPlan").value((Object) null))
				.andExpect(jsonPath("$[1].userId").value(progress))
				.andExpect(jsonPath("$[1].badge").value("IN_PROGRESS"))
				.andExpect(jsonPath("$[1].currentPlan.id").value(planId))
				.andExpect(jsonPath("$[1].currentPlan.goal").value("목표"))
				.andExpect(jsonPath("$[1].currentPlan.phase").value("IN_PROGRESS"))
				.andExpect(jsonPath("$[1].currentPlan.durationWeeks").value(4))
				.andExpect(jsonPath("$[1].currentPlan.dayNumber").value(5))
				.andExpect(jsonPath("$[1].currentPlan.totalDays").value(28))
				.andExpect(jsonPath("$[1].currentPlan.*", hasSize(6)))
				.andExpect(jsonPath("$[1].*", hasSize(4)));
	}

	@Test
	void 상세는_user_currentPlan_pastPlans를_준다() throws Exception {
		long me = user("COACHEE", "ACTIVE", "김민지");
		long past = plan(me, "COMPLETED", "2026-08-01");
		long current = plan(me, "APPROVED", "2026-11-20");

		read(coach, "/api/coach/coachees/" + me)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.*", hasSize(3)))
				.andExpect(jsonPath("$.user.id").value(me))
				.andExpect(jsonPath("$.user.role").value("COACHEE"))
				.andExpect(jsonPath("$.user.status").value("ACTIVE"))
				.andExpect(jsonPath("$.user.realName").value("김민지"))
				.andExpect(jsonPath("$.user.provider").value("KAKAO"))
				.andExpect(jsonPath("$.currentPlan.id").value(current))
				.andExpect(jsonPath("$.currentPlan.phase").value("IN_PROGRESS"))
				.andExpect(jsonPath("$.currentPlan.dayNumber").value(5))
				.andExpect(jsonPath("$.pastPlans", hasSize(1)))
				.andExpect(jsonPath("$.pastPlans[0].id").value(past))
				.andExpect(jsonPath("$.pastPlans[0].phase").value("COMPLETED"));
	}

	@Test
	void 상세에서_끝난_계획만_있으면_currentPlan은_null이다() throws Exception {
		long me = user("COACHEE", "ACTIVE", "김민지");
		plan(me, "STOPPED", "2026-11-01");

		read(coach, "/api/coach/coachees/" + me)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.currentPlan").value((Object) null))
				.andExpect(jsonPath("$.pastPlans[0].phase").value("STOPPED"));
	}

	@Test
	void 상세의_pastPlans_recordedDays는_지우지_않은_기록한_날_수다() throws Exception {
		long me = user("COACHEE", "ACTIVE", "김민지");
		long past = plan(me, "COMPLETED", "2026-08-01");
		for (String date : new String[] { "2026-08-01", "2026-08-02", "2026-08-05" }) {
			jdbc.update("""
					INSERT INTO daily_records (plan_id, record_date, comment, created_at, updated_at, deleted_at)
					VALUES (?, ?, '한마디', now(), now(), CASE WHEN ? THEN now() END)""", past, LocalDate.parse(date),
					date.equals("2026-08-05"));
		}

		read(coach, "/api/coach/coachees/" + me)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.pastPlans", hasSize(1)))
				.andExpect(jsonPath("$.pastPlans[0].id").value(past))
				.andExpect(jsonPath("$.pastPlans[0].recordedDays").value(2));
	}

	@Test
	void 상세에서_없거나_실명_입력_전이거나_지웠거나_코치면_404다() throws Exception {
		long nameRequired = user("COACHEE", "NAME_REQUIRED", null);
		long deleted = user("COACHEE", "ACTIVE", "지움");
		jdbc.update("UPDATE users SET deleted_at = now() WHERE id = ?", deleted);

		for (long id : new long[] { nameRequired, deleted, coach, deleted + 1000 }) {
			expectError(read(coach, "/api/coach/coachees/" + id), ErrorCode.NOT_FOUND);
		}
	}

	@Test
	void 피코칭자가_부르면_403이다() throws Exception {
		long me = user("COACHEE", "ACTIVE", "김민지");

		expectError(read(me, "/api/coach/coachees"), ErrorCode.FORBIDDEN);
		expectError(read(me, "/api/coach/coachees/" + me), ErrorCode.FORBIDDEN);
	}

	@Test
	void 가입_승인_전_피코칭자가_부르면_403_SIGNUP_NOT_APPROVED다() throws Exception {
		long me = user("COACHEE", "PENDING", "김민지");

		expectError(read(me, "/api/coach/coachees"), ErrorCode.SIGNUP_NOT_APPROVED);
		expectError(read(me, "/api/coach/coachees/" + me), ErrorCode.SIGNUP_NOT_APPROVED);
	}

	private ResultActions read(long userId, String path) throws Exception {
		return mockMvc.perform(get(path)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokenProvider.issue(userId)));
	}

	private long user(String role, String status, String name) {
		return jdbc.queryForObject("""
				INSERT INTO users (role, status, real_name, name_created_at, provider, provider_user_id,
				    created_at, updated_at)
				VALUES (?, ?, ?, CASE WHEN ? THEN now() END, 'KAKAO', gen_random_uuid()::text, now(), now())
				RETURNING id""", Long.class, role, status, name, name != null);
	}

	/** 4주 계획. 나중에 넣은 계획이 더 최근이다. */
	private long plan(long userId, String status, String startDate) {
		LocalDate start = LocalDate.parse(startDate);
		return jdbc.queryForObject("""
				INSERT INTO plans (user_id, goal, duration_weeks, status, approved_at, start_date, end_date,
				    created_at, updated_at, submitted_at)
				VALUES (?, '목표', 4, ?, now(), ?, ?, clock_timestamp(), now(), now()) RETURNING id""", Long.class,
				userId, status, start, start.plusDays(27));
	}

	private void expectError(ResultActions result, ErrorCode code) throws Exception {
		result.andExpect(status().is(code.getStatus().value()))
				.andExpect(jsonPath("$.code").value(code.name()))
				.andExpect(jsonPath("$.message").value(code.getMessage()));
	}

}
