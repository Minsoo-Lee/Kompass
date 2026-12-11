package com.kompass.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.Arguments;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import tools.jackson.databind.json.JsonMapper;

import com.kompass.global.error.ErrorCode;
import com.kompass.global.error.ErrorResponse;
import com.kompass.support.IntegrationTest;

/** docs/api-spec.md 1장의 모든 API를 사용자 종류마다 실제 토큰으로 불러 권한을 시험한다. */
// 아직 없는 API가 많다. 401과 403만 아니면 통과한 것으로 본다 (주소마다 정한 업무 에러는 예외)
@IntegrationTest
class PermissionTest {

	private static final List<String> PUBLIC = List.of("POST /api/auth/kakao", "POST /api/auth/refresh");

	private static final List<String> LOGIN = List.of(
			"GET /api/users/me", "HEAD /api/users/me", "PUT /api/users/me/name", "PUT /api/devices");

	private static final List<String> COACHEE_OR_COACH = List.of(
			"POST /api/auth/logout", "DELETE /api/users/me",
			"GET /api/plans/1", "HEAD /api/plans/1", "GET /api/plans/1/records");

	private static final List<String> COACHEE = List.of(
			"POST /api/plans", "GET /api/plans/current", "HEAD /api/plans/current", "GET /api/plans",
			"PUT /api/plans/1", "POST /api/plans/1/stop", "PUT /api/plans/1/records/2026-11-25",
			"POST /api/plans/1/review");

	private static final List<String> COACH = List.of(
			"GET /api/coach/signups", "HEAD /api/coach/signups",
			"POST /api/coach/signups/1/approve", "POST /api/coach/signups/1/reject",
			"GET /api/coach/plans/pending", "POST /api/coach/plans/1/approve", "POST /api/coach/plans/1/reject",
			"POST /api/coach/plans/1/cheer", "GET /api/coach/coachees", "GET /api/coach/coachees/1");

	/** 부르는 사람의 종류. */
	enum Caller {

		ANONYMOUS, NAME_REQUIRED, PENDING, ACTIVE, COACH

	}

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private AccessTokenProvider accessTokenProvider;

	@AfterEach
	void 사용자를_지운다() {
		jdbc.update("DELETE FROM users");
	}

	static Stream<Arguments> cases() {
		return Stream.of(Caller.values()).flatMap(caller -> Stream.of(
				rows(PUBLIC, caller, null),
				rows(LOGIN, caller, caller == Caller.ANONYMOUS ? ErrorCode.UNAUTHORIZED : null),
				rows(COACHEE_OR_COACH, caller, forApproved(caller, true, true)),
				rows(COACHEE, caller, forApproved(caller, true, false)),
				rows(COACH, caller, forApproved(caller, false, true)))
				.flatMap(rows -> rows));
	}

	private static Stream<Arguments> rows(List<String> apis, Caller caller, ErrorCode expected) {
		return apis.stream().map(api -> Arguments.of(api, caller, expected));
	}

	private static ErrorCode forApproved(Caller caller, boolean coachee, boolean coach) {
		return switch (caller) {
			case ANONYMOUS -> ErrorCode.UNAUTHORIZED;
			case NAME_REQUIRED, PENDING -> ErrorCode.SIGNUP_NOT_APPROVED;
			case ACTIVE -> coachee ? null : ErrorCode.FORBIDDEN;
			case COACH -> coach ? null : ErrorCode.FORBIDDEN;
		};
	}

	// expected가 null이면 통과한다
	@ParameterizedTest(name = "{1}: {0} -> {2}")
	@MethodSource("cases")
	void 표의_권한대로_답한다(String api, Caller caller, ErrorCode expected) throws Exception {
		ResultActions result = call(api, caller);

		if (expected != null) {
			expectError(result, expected, api.startsWith("HEAD"));
			return;
		}
		expectPassed(result.andReturn().getResponse(), businessError(api, caller));
	}

	@ParameterizedTest
	@CsvSource({
			"GET /nothing,ANONYMOUS,UNAUTHORIZED",
			"GET /nothing,NAME_REQUIRED,SIGNUP_NOT_APPROVED",
			"GET /nothing,PENDING,SIGNUP_NOT_APPROVED",
			"GET /nothing,ACTIVE,NOT_FOUND",
			"GET /nothing,COACH,NOT_FOUND",
			"GET /api/coaches,ACTIVE,NOT_FOUND",
			"DELETE /api/plans/1,PENDING,SIGNUP_NOT_APPROVED",
			"GET /api/auth/kakao,ANONYMOUS,UNAUTHORIZED",
			"POST /api/auth/kakao/more,ANONYMOUS,UNAUTHORIZED",
			"GET /api/devices,PENDING,SIGNUP_NOT_APPROVED"
	})
	void 표에_없는_주소는_승인된_사용자에게만_404다(String api, Caller caller, ErrorCode expected) throws Exception {
		expectError(call(api, caller), expected, false);
	}

	static Stream<Arguments> unlistedCoachCases() {
		return Stream.of("GET /api/coach/nothing", "POST /api/coach/nothing", "PUT /api/coach/nothing",
				"DELETE /api/coach/nothing", "POST /api/coach/plans/1/nothing", "GET /api/coach", "POST /api/coach",
				"GET /api/coach/")
				.flatMap(api -> Stream.of(Caller.values()).map(caller -> Arguments.of(api, caller,
						caller == Caller.COACH ? ErrorCode.NOT_FOUND : forApproved(caller, false, true))));
	}

	@ParameterizedTest(name = "{1}: {0} -> {2}")
	@MethodSource("unlistedCoachCases")
	void 표에_없는_코치_주소는_코치에게만_404다(String api, Caller caller, ErrorCode expected) throws Exception {
		expectError(call(api, caller), expected, false);
	}

	// status는 피코칭자에게만 뜻이 있다
	@Test
	void 코치는_status와_상관없이_코치다() throws Exception {
		String token = token("COACH", "NAME_REQUIRED");

		ResultActions result = mockMvc.perform(builder("GET /api/coach/nothing")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));

		expectError(result, ErrorCode.NOT_FOUND, false);
	}

	@ParameterizedTest
	@CsvSource({ "ANONYMOUS,UNAUTHORIZED", "PENDING,SIGNUP_NOT_APPROVED", "ACTIVE,NOT_FOUND" })
	void local이_아니면_테스트_로그인은_공개가_아니다(Caller caller, ErrorCode expected) throws Exception {
		expectError(call("POST /api/dev/login", caller), expected, false);
	}

	// 본문이 없으면 400이라 위의 표로는 업무 에러까지 가지 않는다
	@ParameterizedTest
	@EnumSource(Caller.class)
	void 갱신은_누가_불러도_정한_업무_에러로만_답한다(Caller caller) throws Exception {
		String api = "POST /api/auth/refresh";
		MockHttpServletRequestBuilder request = authorize(builder(api), caller)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"refreshToken\":\"nothing\"}");

		expectError(mockMvc.perform(request), businessError(api, caller), false);
	}

	// 위의 표는 업무 에러를 허용만 하므로 코치의 탈퇴가 실제로 COACH_CANNOT_WITHDRAW인지 따로 본다
	@ParameterizedTest
	@CsvSource({ "ANONYMOUS,UNAUTHORIZED", "NAME_REQUIRED,SIGNUP_NOT_APPROVED", "PENDING,SIGNUP_NOT_APPROVED",
			"COACH,COACH_CANNOT_WITHDRAW" })
	void 승인된_피코칭자가_아니면_탈퇴하지_못한다(Caller caller, ErrorCode expected) throws Exception {
		expectError(call("DELETE /api/users/me", caller), expected, false);
	}

	/** 보안 규칙은 통과했지만 서비스가 401이나 403으로 답할 수 있는 업무 에러. 없으면 null이다. */
	private static ErrorCode businessError(String api, Caller caller) {
		return switch (api) {
			case "POST /api/auth/kakao" -> ErrorCode.INVALID_SOCIAL_TOKEN;
			case "POST /api/auth/refresh" -> ErrorCode.INVALID_REFRESH_TOKEN;
			case "DELETE /api/users/me" -> caller == Caller.COACH ? ErrorCode.COACH_CANNOT_WITHDRAW : null;
			default -> null;
		};
	}

	/** 401과 403은 그 주소의 업무 에러일 때만 통과다. 본문이 비어 있어도 실패다. */
	private void expectPassed(MockHttpServletResponse response, ErrorCode allowed) throws Exception {
		if (response.getStatus() != 401 && response.getStatus() != 403) {
			return;
		}
		assertThat(allowed).as("허용하는 업무 에러. 응답 상태 %d", response.getStatus()).isNotNull();
		assertThat(response.getStatus()).isEqualTo(allowed.getStatus().value());
		String body = response.getContentAsString();
		assertThat(body).as("상태 %d의 본문", response.getStatus()).isNotEmpty();
		assertThat(jsonMapper.readValue(body, ErrorResponse.class).code()).isEqualTo(allowed.name());
	}

	private ResultActions call(String api, Caller caller) throws Exception {
		return mockMvc.perform(authorize(builder(api), caller));
	}

	private MockHttpServletRequestBuilder authorize(MockHttpServletRequestBuilder request, Caller caller) {
		if (caller != Caller.ANONYMOUS) {
			String token = caller == Caller.COACH ? token("COACH", "ACTIVE") : token("COACHEE", caller.name());
			request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
		}
		return request;
	}

	private MockHttpServletRequestBuilder builder(String api) {
		String[] parts = api.split(" ");
		return request(HttpMethod.valueOf(parts[0]), parts[1]);
	}

	private String token(String role, String status) {
		return accessTokenProvider.issue(jdbc.queryForObject("""
				INSERT INTO users (role, status, provider, provider_user_id, created_at, updated_at)
				VALUES (?, ?, 'KAKAO', 'permission', now(), now()) RETURNING id""", Long.class, role, status));
	}

	private void expectError(ResultActions result, ErrorCode code, boolean head) throws Exception {
		result.andExpect(status().is(code.getStatus().value()));
		// HEAD 응답의 본문은 서버가 버린다
		if (head) {
			return;
		}
		result.andExpect(content().contentType(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.length()").value(3))
				.andExpect(jsonPath("$.code").value(code.name()))
				.andExpect(jsonPath("$.message").value(code.getMessage()))
				.andExpect(jsonPath("$.fieldErrors").isArray())
				.andExpect(jsonPath("$.fieldErrors").isEmpty());
	}

}
