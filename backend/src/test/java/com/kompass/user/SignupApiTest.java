package com.kompass.user;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.kompass.auth.dto.IssuedTokens;
import com.kompass.auth.service.TokenService;
import com.kompass.global.error.ErrorCode;
import com.kompass.global.security.AccessTokenProvider;
import com.kompass.support.IntegrationTest;

/** 코치의 가입 승인 API를 실제 토큰으로 시험한다. */
@IntegrationTest
class SignupApiTest {

	@MockitoBean
	private Clock clock;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private AccessTokenProvider accessTokenProvider;

	@Autowired
	private TokenService tokenService;

	private long coach;

	@BeforeEach
	void 시계를_고정하고_코치를_만든다() {
		Mockito.when(clock.getZone()).thenReturn(ZoneId.of("Asia/Seoul"));
		Mockito.when(clock.instant()).thenReturn(Instant.parse("2026-11-30T12:30:00Z"));
		coach = user("COACH", "ACTIVE", "코치", "2026-11-01T09:00:00+09:00");
	}

	@AfterEach
	void 사용자를_지운다() {
		jdbc.update("DELETE FROM users");
	}

	@Test
	void 대기_목록을_오래_기다린_순으로_준다() throws Exception {
		long late = user("COACHEE", "PENDING", "늦게", "2026-11-29T10:00:00.5+09:00");
		long early = user("COACHEE", "PENDING", "먼저", "2026-11-28T10:00:00+09:00");
		user("COACHEE", "NAME_REQUIRED", null, "2026-11-27T10:00:00+09:00");

		mockMvc.perform(asCoach(get("/api/coach/signups")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].length()").value(4))
				.andExpect(jsonPath("$[0].userId").value(early))
				.andExpect(jsonPath("$[0].realName").value("먼저"))
				.andExpect(jsonPath("$[0].provider").value("KAKAO"))
				.andExpect(jsonPath("$[0].requestedAt").value("2026-11-28T10:00:00+09:00"))
				.andExpect(jsonPath("$[1].userId").value(late))
				.andExpect(jsonPath("$[1].requestedAt").value("2026-11-29T10:00:00+09:00"));
	}

	@Test
	void 먼저_로그인했어도_실명을_늦게_낸_사람은_뒤에_오고_요청_시각은_실명_제출_시각이다() throws Exception {
		long slow = user("COACHEE", "PENDING", "늦게냄", "2026-11-20T10:00:00+09:00");
		jdbc.update("UPDATE users SET name_created_at = '2026-11-29T15:00:00+09:00' WHERE id = ?", slow);
		long fast = user("COACHEE", "PENDING", "먼저냄", "2026-11-25T10:00:00+09:00");

		mockMvc.perform(asCoach(get("/api/coach/signups")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].userId").value(fast))
				.andExpect(jsonPath("$[0].requestedAt").value("2026-11-25T10:00:00+09:00"))
				.andExpect(jsonPath("$[1].userId").value(slow))
				.andExpect(jsonPath("$[1].requestedAt").value("2026-11-29T15:00:00+09:00"));
	}

	@Test
	void 실명을_내면_그_시각이_요청_시각이다() throws Exception {
		long id = user("COACHEE", "NAME_REQUIRED", null, "2026-11-01T10:00:00+09:00");
		mockMvc.perform(put("/api/users/me/name")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokenProvider.issue(id))
				.contentType(MediaType.APPLICATION_JSON).content("{\"realName\":\"김민지\"}"))
				.andExpect(status().isOk());

		mockMvc.perform(asCoach(get("/api/coach/signups")))
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].userId").value(id))
				.andExpect(jsonPath("$[0].requestedAt").value("2026-11-30T21:30:00+09:00"));
	}

	@Test
	void 대기자가_없으면_빈_배열이다() throws Exception {
		mockMvc.perform(asCoach(get("/api/coach/signups")))
				.andExpect(status().isOk())
				.andExpect(content().json("[]"));
	}

	@Test
	void 승인하면_활성_사용자를_주고_그_사람이_다른_API를_쓸_수_있다() throws Exception {
		long id = user("COACHEE", "PENDING", "김민지", "2026-11-28T10:00:00+09:00");
		expectError(logout(id), ErrorCode.SIGNUP_NOT_APPROVED);

		mockMvc.perform(asCoach(post("/api/coach/signups/{userId}/approve", id)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(5))
				.andExpect(jsonPath("$.id").value(id))
				.andExpect(jsonPath("$.role").value("COACHEE"))
				.andExpect(jsonPath("$.status").value("ACTIVE"))
				.andExpect(jsonPath("$.realName").value("김민지"))
				.andExpect(jsonPath("$.provider").value("KAKAO"));

		logout(id).andExpect(status().isNoContent());
		mockMvc.perform(asCoach(get("/api/coach/signups"))).andExpect(content().json("[]"));
	}

	@Test
	void 거절하면_204이고_그_사람의_토큰은_모두_401이다() throws Exception {
		long id = user("COACHEE", "PENDING", "김민지", "2026-11-28T10:00:00+09:00");
		IssuedTokens tokens = tokenService.issue(id);

		mockMvc.perform(asCoach(post("/api/coach/signups/{userId}/reject", id)))
				.andExpect(status().isNoContent())
				.andExpect(content().string(""));

		expectError(mockMvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
				.content("{\"refreshToken\":\"" + tokens.refreshToken() + "\"}")), ErrorCode.INVALID_REFRESH_TOKEN);
		expectError(mockMvc.perform(get("/api/users/me")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.accessToken())), ErrorCode.UNAUTHORIZED);
	}

	@ParameterizedTest
	@CsvSource({ "NAME_REQUIRED,", "ACTIVE,김민지" })
	void 대기가_아니면_409다(String status, String name) throws Exception {
		long id = user("COACHEE", status, name, "2026-11-28T10:00:00+09:00");

		expectError(mockMvc.perform(asCoach(post("/api/coach/signups/{userId}/approve", id))),
				ErrorCode.NOT_PENDING_SIGNUP);
		expectError(mockMvc.perform(asCoach(post("/api/coach/signups/{userId}/reject", id))),
				ErrorCode.NOT_PENDING_SIGNUP);
	}

	@Test
	void 없는_사용자는_404다() throws Exception {
		long missing = coach + 1000;

		expectError(mockMvc.perform(asCoach(post("/api/coach/signups/{userId}/approve", missing))),
				ErrorCode.NOT_FOUND);
		expectError(mockMvc.perform(asCoach(post("/api/coach/signups/{userId}/reject", missing))),
				ErrorCode.NOT_FOUND);
	}

	@Test
	void 숫자가_아닌_ID는_400이다() throws Exception {
		expectError(mockMvc.perform(asCoach(post("/api/coach/signups/abc/approve"))), ErrorCode.VALIDATION_ERROR);
	}

	@ParameterizedTest
	@CsvSource({ "ACTIVE,김민지,FORBIDDEN", "PENDING,김민지,SIGNUP_NOT_APPROVED",
			"NAME_REQUIRED,,SIGNUP_NOT_APPROVED" })
	void 코치가_아니면_403이고_바꾸지_않는다(String status, String name, ErrorCode expected) throws Exception {
		long caller = user("COACHEE", status, name, "2026-11-28T10:00:00+09:00");
		long target = user("COACHEE", "PENDING", "대기", "2026-11-28T10:00:00+09:00");
		String bearer = "Bearer " + accessTokenProvider.issue(caller);

		expectError(mockMvc.perform(get("/api/coach/signups").header(HttpHeaders.AUTHORIZATION, bearer)), expected);
		expectError(mockMvc.perform(post("/api/coach/signups/{userId}/approve", target)
				.header(HttpHeaders.AUTHORIZATION, bearer)), expected);
		expectError(mockMvc.perform(post("/api/coach/signups/{userId}/reject", target)
				.header(HttpHeaders.AUTHORIZATION, bearer)), expected);
		expectError(mockMvc.perform(post("/api/coach/signups/{userId}/approve", target)), ErrorCode.UNAUTHORIZED);

		mockMvc.perform(asCoach(get("/api/coach/signups")))
				.andExpect(jsonPath("$[?(@.userId == " + target + ")]").exists());
	}

	private ResultActions logout(long id) throws Exception {
		return mockMvc.perform(post("/api/auth/logout")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokenProvider.issue(id))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"refreshToken\":\"nothing\"}"));
	}

	private MockHttpServletRequestBuilder asCoach(MockHttpServletRequestBuilder request) {
		return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokenProvider.issue(coach));
	}

	// 실명을 낸 상태면 실명 제출 시각을 만든 시각과 같게 둔다
	private long user(String role, String status, String realName, String createdAt) {
		return jdbc.queryForObject("""
				INSERT INTO users (role, status, real_name, provider, provider_user_id, name_created_at,
					created_at, updated_at)
				VALUES (?, ?, ?, 'KAKAO', gen_random_uuid()::text,
					CASE WHEN ? = 'NAME_REQUIRED' THEN NULL ELSE ?::timestamptz END, ?::timestamptz, ?::timestamptz)
				RETURNING id""",
				Long.class, role, status, realName, status, createdAt, createdAt, createdAt);
	}

	private void expectError(ResultActions result, ErrorCode code) throws Exception {
		result.andExpect(status().is(code.getStatus().value()))
				.andExpect(jsonPath("$.code").value(code.name()))
				.andExpect(jsonPath("$.message").value(code.getMessage()))
				.andExpect(jsonPath("$.fieldErrors").isEmpty());
	}

}
