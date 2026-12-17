package com.kompass.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.kompass.global.error.ErrorCode;
import com.kompass.global.security.AccessTokenProvider;
import com.kompass.support.IntegrationTest;

/** 응원글 쓰기 API를 실제 토큰으로 시험한다. 오늘은 2026-11-24(한국)이다. */
@IntegrationTest
class CheerApiTest {

	/** 이 날 시작한 4주 계획은 2026-11-16에 끝났다. */
	private static final String ENDED = "2026-10-20";

	@MockitoBean
	private Clock clock;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private AccessTokenProvider accessTokenProvider;

	private long coachee;

	private long coach;

	@BeforeEach
	void 시계를_고정한다() {
		Mockito.when(clock.getZone()).thenReturn(ZoneId.of("Asia/Seoul"));
		Mockito.when(clock.instant()).thenReturn(Instant.from(OffsetDateTime.parse("2026-11-24T09:30:00+09:00")));
		coachee = user("COACHEE");
		coach = user("COACH");
	}

	@AfterEach
	void 사용자를_지운다() {
		jdbc.update("DELETE FROM users");
	}

	@Test
	void 응원글을_쓰면_201과_완료된_Plan을_준다() throws Exception {
		long planId = reviewedPlan();

		write(coach, planId, body("  한 달 동안\n수고했어요 👏  "))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(planId))
				.andExpect(jsonPath("$.phase").value("COMPLETED"))
				.andExpect(jsonPath("$.review.content").value("복기"))
				.andExpect(jsonPath("$.cheer.content").value("한 달 동안\n수고했어요 👏"))
				.andExpect(jsonPath("$.cheer.createdAt").value("2026-11-24T09:30:00+09:00"));

		assertThat(jdbc.queryForObject("SELECT status FROM plans WHERE id = ?", String.class, planId))
				.isEqualTo("COMPLETED");
		read(coachee, "/api/plans/" + planId)
				.andExpect(jsonPath("$.phase").value("COMPLETED"))
				.andExpect(jsonPath("$.cheer.content").value("한 달 동안\n수고했어요 👏"));
		read(coach, "/api/plans/" + planId)
				.andExpect(jsonPath("$.cheer.content").value("한 달 동안\n수고했어요 👏"));
	}

	@Test
	void 응원글을_지우면_상세의_cheer만_null이다() throws Exception {
		long planId = reviewedPlan();
		write(coach, planId, body("응원")).andExpect(status().isCreated());
		jdbc.update("UPDATE cheers SET deleted_at = now() WHERE review_id = (SELECT id FROM reviews WHERE plan_id = ?)",
				planId);

		read(coachee, "/api/plans/" + planId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.review.content").value("복기"))
				.andExpect(jsonPath("$.cheer").value(nullValue()));
	}

	@Test
	void 복기를_지우면_상세의_review와_cheer가_null이다() throws Exception {
		long planId = reviewedPlan();
		write(coach, planId, body("응원")).andExpect(status().isCreated());
		jdbc.update("UPDATE reviews SET deleted_at = now() WHERE plan_id = ?", planId);

		read(coachee, "/api/plans/" + planId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.review").value(nullValue()))
				.andExpect(jsonPath("$.cheer").value(nullValue()));
	}

	@Test
	void 두_번째로_내면_409이고_처음_것이_남는다() throws Exception {
		long planId = reviewedPlan();
		write(coach, planId, body("처음")).andExpect(status().isCreated());

		expectError(write(coach, planId, body("두 번째")), ErrorCode.CHEER_NOT_AVAILABLE);
		assertThat(jdbc.queryForList("SELECT content FROM cheers", String.class)).containsExactly("처음");
	}

	@ParameterizedTest
	@CsvSource({ "APPROVED,2026-11-20", "APPROVED,2026-10-28", "APPROVED,2026-11-25", "STOPPED,2026-11-20",
			"PENDING,", "REJECTED," })
	void 응원_대기가_아니면_CHEER_NOT_AVAILABLE이다(String status, String startDate) throws Exception {
		// 2026-10-20에 시작한 APPROVED는 복기 전(REVIEW_PENDING)이고, 2026-10-28은 오늘 끝나 진행 중이다
		long planId = plan(status, startDate);

		expectError(write(coach, planId, body("응원")), ErrorCode.CHEER_NOT_AVAILABLE);
		expectNoCheer();
		assertThat(jdbc.queryForObject("SELECT status FROM plans WHERE id = ?", String.class, planId))
				.isEqualTo(status);
	}

	@Test
	void 복기_전이면_CHEER_NOT_AVAILABLE이다() throws Exception {
		long planId = plan("APPROVED", ENDED);

		expectError(write(coach, planId, body("응원")), ErrorCode.CHEER_NOT_AVAILABLE);
		expectNoCheer();
	}

	@ParameterizedTest
	@ValueSource(strings = { "{}", "{\"content\":null}", "{\"content\":\"\"}", "{\"content\":\" \\n \"}" })
	void 응원글이_없거나_비면_400이다(String json) throws Exception {
		long planId = reviewedPlan();

		expectContentError(write(coach, planId, json), "응원글을 적어 주세요");
	}

	@Test
	void 응원글은_2000자까지다() throws Exception {
		long planId = reviewedPlan();

		expectContentError(write(coach, planId, body("가".repeat(2001))), "응원글은 2000자까지 쓸 수 있어요");
		write(coach, planId, body("가".repeat(2000))).andExpect(status().isCreated());
	}

	@ParameterizedTest
	@ValueSource(strings = { "응\u200B원", "\u200D응원", "응원\r다음", "\u3164" })
	void 응원글에_보이지_않는_글자는_400이다(String content) throws Exception {
		long planId = reviewedPlan();

		expectContentError(write(coach, planId, body(content)), "보이지 않는 글자는 쓸 수 없어요");
	}

	@Test
	void 지운_계획이나_없는_계획은_404다() throws Exception {
		long deleted = reviewedPlan();
		jdbc.update("UPDATE plans SET deleted_at = now() WHERE id = ?", deleted);

		expectError(write(coach, deleted, body("응원")), ErrorCode.NOT_FOUND);
		expectError(write(coach, deleted + 1000, body("응원")), ErrorCode.NOT_FOUND);
		expectNoCheer();
	}

	@Test
	void 코치가_아니면_403이다() throws Exception {
		long planId = reviewedPlan();

		expectError(write(coachee, planId, body("응원")), ErrorCode.FORBIDDEN);
		expectNoCheer();
	}

	private ResultActions write(long userId, long planId, String json) throws Exception {
		return mockMvc.perform(post("/api/coach/plans/" + planId + "/cheer")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokenProvider.issue(userId))
				.contentType(MediaType.APPLICATION_JSON)
				.content(json));
	}

	private ResultActions read(long userId, String path) throws Exception {
		return mockMvc.perform(get(path)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokenProvider.issue(userId)));
	}

	private static String body(String content) {
		return "{\"content\":\"" + content.replace("\n", "\\n").replace("\r", "\\r") + "\"}";
	}

	/** 복기를 낸 응원 대기 계획. */
	private long reviewedPlan() {
		long planId = plan("REVIEWED", ENDED);
		jdbc.update("""
				INSERT INTO reviews (plan_id, content, created_at, updated_at)
				VALUES (?, '복기', now(), now())""", planId);
		return planId;
	}

	/** 피코칭자의 4주 계획. startDate가 있으면 종료일을 채운다. */
	private long plan(String status, String startDate) {
		LocalDate start = startDate == null ? null : LocalDate.parse(startDate);
		return jdbc.queryForObject("""
				INSERT INTO plans (user_id, goal, duration_weeks, status, approved_at, start_date, end_date,
				    created_at, updated_at, submitted_at)
				VALUES (?, '목표', 4, ?, ?, ?, ?, now(), now(), now()) RETURNING id""", Long.class, coachee, status,
				start == null ? null : OffsetDateTime.parse(start.minusDays(1) + "T19:00:00+09:00"), start,
				start == null ? null : start.plusDays(27));
	}

	private long user(String role) {
		return jdbc.queryForObject("""
				INSERT INTO users (role, status, real_name, provider, provider_user_id, created_at, updated_at)
				VALUES (?, 'ACTIVE', '김민지', 'KAKAO', gen_random_uuid()::text, now(), now()) RETURNING id""",
				Long.class, role);
	}

	private void expectNoCheer() {
		assertThat(jdbc.queryForObject("SELECT count(*) FROM cheers", Integer.class)).isZero();
	}

	private void expectContentError(ResultActions result, String reason) throws Exception {
		result.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.fieldErrors", hasSize(1)))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("content"))
				.andExpect(jsonPath("$.fieldErrors[0].reason").value(reason));
		expectNoCheer();
	}

	private void expectError(ResultActions result, ErrorCode code) throws Exception {
		result.andExpect(status().is(code.getStatus().value()))
				.andExpect(jsonPath("$.code").value(code.name()))
				.andExpect(jsonPath("$.message").value(code.getMessage()))
				.andExpect(jsonPath("$.fieldErrors", hasSize(0)));
	}

}
