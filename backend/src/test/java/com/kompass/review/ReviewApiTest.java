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

/** 복기 쓰기 API를 실제 토큰으로 시험한다. 오늘은 2026-11-24(한국)이다. */
@IntegrationTest
class ReviewApiTest {

	/** 이 날 시작한 4주 계획은 2026-11-16에 끝나 오늘은 복기 대기다. */
	private static final String ENDED = "2026-10-20";

	@MockitoBean
	private Clock clock;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private AccessTokenProvider accessTokenProvider;

	private long me;

	@BeforeEach
	void 시계를_고정한다() {
		Mockito.when(clock.getZone()).thenReturn(ZoneId.of("Asia/Seoul"));
		Mockito.when(clock.instant()).thenReturn(Instant.from(OffsetDateTime.parse("2026-11-24T09:30:00+09:00")));
		me = user("COACHEE");
	}

	@AfterEach
	void 사용자를_지운다() {
		jdbc.update("DELETE FROM users");
	}

	@Test
	void 복기를_쓰면_201과_응원_대기_Plan을_준다() throws Exception {
		long planId = plan(me, "APPROVED", ENDED);

		write(me, planId, body("  한 달 동안\n잘 걸었다 🙂  "))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(planId))
				.andExpect(jsonPath("$.phase").value("CHEER_PENDING"))
				.andExpect(jsonPath("$.review.content").value("한 달 동안\n잘 걸었다 🙂"))
				.andExpect(jsonPath("$.review.createdAt").value("2026-11-24T09:30:00+09:00"))
				.andExpect(jsonPath("$.cheer").value(nullValue()));

		assertThat(jdbc.queryForObject("SELECT status FROM plans WHERE id = ?", String.class, planId))
				.isEqualTo("REVIEWED");
		read(me, "/api/plans/" + planId)
				.andExpect(jsonPath("$.phase").value("CHEER_PENDING"))
				.andExpect(jsonPath("$.review.content").value("한 달 동안\n잘 걸었다 🙂"));
		read(user("COACH"), "/api/plans/" + planId)
				.andExpect(jsonPath("$.review.content").value("한 달 동안\n잘 걸었다 🙂"));
	}

	@Test
	void 복기를_쓰기_전에는_review가_null이다() throws Exception {
		long planId = plan(me, "APPROVED", ENDED);

		read(me, "/api/plans/" + planId)
				.andExpect(jsonPath("$.phase").value("REVIEW_PENDING"))
				.andExpect(jsonPath("$.review").value(nullValue()));
	}

	@Test
	void 중단한_계획의_상세는_200이고_phase가_STOPPED다() throws Exception {
		long planId = plan(me, "STOPPED", "2026-11-20");

		read(me, "/api/plans/" + planId)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.phase").value("STOPPED"));
	}

	@Test
	void 두_번째로_내면_409이고_처음_것이_남는다() throws Exception {
		long planId = plan(me, "APPROVED", ENDED);
		write(me, planId, body("처음")).andExpect(status().isCreated());

		expectError(write(me, planId, body("두 번째")), ErrorCode.REVIEW_NOT_AVAILABLE);
		assertThat(jdbc.queryForList("SELECT content FROM reviews", String.class)).containsExactly("처음");
	}

	@ParameterizedTest
	@CsvSource({ "APPROVED,2026-11-20", "APPROVED,2026-11-25", "APPROVED,2026-10-28", "STOPPED,2026-11-20",
			"COMPLETED,2026-10-20", "PENDING,", "REJECTED," })
	void 복기_대기가_아니면_REVIEW_NOT_AVAILABLE이다(String status, String startDate) throws Exception {
		// 2026-10-28에 시작하면 종료일이 오늘이라 아직 진행 중이다
		long planId = plan(me, status, startDate);

		expectError(write(me, planId, body("복기")), ErrorCode.REVIEW_NOT_AVAILABLE);
		expectNoReview();
		assertThat(jdbc.queryForObject("SELECT status FROM plans WHERE id = ?", String.class, planId))
				.isEqualTo(status);
	}

	@ParameterizedTest
	@ValueSource(strings = { "{}", "{\"content\":null}", "{\"content\":\"\"}", "{\"content\":\" \\n \"}" })
	void 복기가_없거나_비면_400이다(String json) throws Exception {
		long planId = plan(me, "APPROVED", ENDED);

		expectContentError(write(me, planId, json), "복기를 적어 주세요");
	}

	@Test
	void 복기는_2000자까지다() throws Exception {
		long planId = plan(me, "APPROVED", ENDED);

		expectContentError(write(me, planId, body("가".repeat(2001))), "복기는 2000자까지 쓸 수 있어요");
		write(me, planId, body("가".repeat(2000))).andExpect(status().isCreated());
	}

	@ParameterizedTest
	@ValueSource(strings = { "복\u200B기", "\u200D복기", "복기\r다음", "\u3164" })
	void 복기에_보이지_않는_글자는_400이다(String content) throws Exception {
		long planId = plan(me, "APPROVED", ENDED);

		expectContentError(write(me, planId, body(content)), "보이지 않는 글자는 쓸 수 없어요");
	}

	@Test
	void 이모지를_잇는_글자는_가운데에_쓸_수_있다() throws Exception {
		long planId = plan(me, "APPROVED", ENDED);

		write(me, planId, body("가족 👨\u200D👩\u200D👧")).andExpect(status().isCreated());
	}

	@Test
	void 남의_계획이나_지운_계획이나_없는_계획은_404다() throws Exception {
		long others = plan(user("COACHEE"), "APPROVED", ENDED);
		long deleted = plan(me, "APPROVED", ENDED);
		jdbc.update("UPDATE plans SET deleted_at = now() WHERE id = ?", deleted);

		expectError(write(me, others, body("복기")), ErrorCode.NOT_FOUND);
		expectError(write(me, deleted, body("복기")), ErrorCode.NOT_FOUND);
		expectError(write(me, others + deleted + 1000, body("복기")), ErrorCode.NOT_FOUND);
		expectNoReview();
	}

	@Test
	void 코치는_403이다() throws Exception {
		long planId = plan(me, "APPROVED", ENDED);

		expectError(write(user("COACH"), planId, body("복기")), ErrorCode.FORBIDDEN);
		expectNoReview();
	}

	private ResultActions write(long userId, long planId, String json) throws Exception {
		return mockMvc.perform(post("/api/plans/" + planId + "/review")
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

	/** 4주 계획. startDate가 있으면 종료일을 채운다. */
	private long plan(long userId, String status, String startDate) {
		LocalDate start = startDate == null ? null : LocalDate.parse(startDate);
		return jdbc.queryForObject("""
				INSERT INTO plans (user_id, goal, duration_weeks, status, approved_at, start_date, end_date,
				    created_at, updated_at, submitted_at)
				VALUES (?, '목표', 4, ?, ?, ?, ?, now(), now(), now()) RETURNING id""", Long.class, userId, status,
				start == null ? null : OffsetDateTime.parse(start.minusDays(1) + "T19:00:00+09:00"), start,
				start == null ? null : start.plusDays(27));
	}

	private long user(String role) {
		return jdbc.queryForObject("""
				INSERT INTO users (role, status, real_name, provider, provider_user_id, created_at, updated_at)
				VALUES (?, 'ACTIVE', '김민지', 'KAKAO', gen_random_uuid()::text, now(), now()) RETURNING id""",
				Long.class, role);
	}

	private void expectNoReview() {
		assertThat(jdbc.queryForObject("SELECT count(*) FROM reviews", Integer.class)).isZero();
	}

	private void expectContentError(ResultActions result, String reason) throws Exception {
		result.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.fieldErrors", hasSize(1)))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("content"))
				.andExpect(jsonPath("$.fieldErrors[0].reason").value(reason));
		expectNoReview();
	}

	private void expectError(ResultActions result, ErrorCode code) throws Exception {
		result.andExpect(status().is(code.getStatus().value()))
				.andExpect(jsonPath("$.code").value(code.name()))
				.andExpect(jsonPath("$.message").value(code.getMessage()))
				.andExpect(jsonPath("$.fieldErrors", hasSize(0)));
	}

}
