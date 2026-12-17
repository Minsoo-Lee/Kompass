package com.kompass.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.kompass.auth.dto.IssuedTokens;
import com.kompass.auth.service.TokenService;
import com.kompass.global.error.ErrorCode;
import com.kompass.global.security.AccessTokenProvider;
import com.kompass.support.IntegrationTest;

/** 내 정보, 실명 입력, 탈퇴 API를 실제 토큰으로 시험한다. */
@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class UserApiTest {

	private static final String EMPTY_REASON = "실명을 적어 주세요";

	private static final String TOO_LONG_REASON = "실명은 20자까지 쓸 수 있어요";

	@MockitoBean
	private Clock clock;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private AccessTokenProvider accessTokenProvider;

	@Autowired
	private LoggingSystem loggingSystem;

	@Autowired
	private TokenService tokenService;

	@BeforeEach
	void 시계를_고정한다() {
		Mockito.when(clock.getZone()).thenReturn(ZoneId.of("Asia/Seoul"));
		Mockito.when(clock.instant()).thenReturn(Instant.parse("2026-11-30T12:30:00Z"));
	}

	@AfterEach
	void 사용자를_지운다() {
		jdbc.update("DELETE FROM users");
		loggingSystem.setLogLevel("org.springframework.web", null);
	}

	@ParameterizedTest
	@CsvSource({ "COACHEE,NAME_REQUIRED,", "COACHEE,PENDING,김민지", "COACHEE,ACTIVE,김민지", "COACH,ACTIVE,코치" })
	void 누구나_내_정보를_본다(String role, String status, String name) throws Exception {
		long id = user(role, status, name);

		mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, bearer(id)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(5))
				.andExpect(jsonPath("$.id").value(id))
				.andExpect(jsonPath("$.role").value(role))
				.andExpect(jsonPath("$.status").value(status))
				.andExpect(jsonPath("$.realName").value((Object) name))
				.andExpect(jsonPath("$.provider").value("KAKAO"));
	}

	@Test
	void 토큰이_없으면_401이다() throws Exception {
		expectError(mockMvc.perform(get("/api/users/me")), ErrorCode.UNAUTHORIZED);
		expectError(mockMvc.perform(put("/api/users/me/name").contentType(MediaType.APPLICATION_JSON)
				.content("{\"realName\":\"김민지\"}")), ErrorCode.UNAUTHORIZED);
	}

	@ParameterizedTest
	@ValueSource(strings = { "김민지", "  김민지  ", "　김민지\t", "가나다라마바사아자차카타파하가나다라마바" })
	void 앞뒤_공백을_지우고_실명을_저장한다(String input) throws Exception {
		long id = user("COACHEE", "NAME_REQUIRED", null);
		String expected = input.strip();

		setName(id, "{\"realName\":\"" + input.replace("\t", "\\t") + "\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(5))
				.andExpect(jsonPath("$.id").value(id))
				.andExpect(jsonPath("$.role").value("COACHEE"))
				.andExpect(jsonPath("$.status").value("PENDING"))
				.andExpect(jsonPath("$.realName").value(expected))
				.andExpect(jsonPath("$.provider").value("KAKAO"));

		assertThat(jdbc.queryForMap("SELECT real_name, status FROM users WHERE id = ?", id))
				.containsEntry("real_name", expected).containsEntry("status", "PENDING");
	}

	@Test
	void 앞뒤_NBSP도_지우고_실명을_저장한다() throws Exception {
		long id = user("COACHEE", "NAME_REQUIRED", null);

		setName(id, "{\"realName\":\"\\u00A0홍길동\\u00A0\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.realName").value("홍길동"));

		assertThat(jdbc.queryForObject("SELECT real_name FROM users WHERE id = ?", String.class, id))
				.isEqualTo("홍길동");
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = { "\\u3000홍길동\\u3000|홍길동", "홍 길동|홍 길동", "홍\\u00A0길동|홍\u00A0길동",
			"\\u3000홍\\u00A0길동|홍\u00A0길동" })
	void 앞뒤_전각_공백은_지우고_가운데_공백은_그대로_저장한다(String jsonValue, String expected) throws Exception {
		long id = user("COACHEE", "NAME_REQUIRED", null);

		setName(id, "{\"realName\":\"" + jsonValue + "\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.realName").value(expected));

		assertThat(jdbc.queryForObject("SELECT real_name FROM users WHERE id = ?", String.class, id))
				.isEqualTo(expected);
	}

	@Test
	void 가운데_공백이_아주_길어도_빨리_400이다() {
		long id = user("COACHEE", "NAME_REQUIRED", null);
		String json = "{\"realName\":\"a" + " ".repeat(100_000) + "a\"}";

		assertTimeoutPreemptively(Duration.ofSeconds(5), () -> setName(id, json)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("realName"))
				.andExpect(jsonPath("$.fieldErrors[0].reason").value(TOO_LONG_REASON)));
	}

	@ParameterizedTest
	@ValueSource(strings = { "{}", "{\"realName\":null}", "{\"realName\":\"\"}", "{\"realName\":\"   \"}",
			"{\"realName\":\"　\"}", "{\"realName\":\"\\u00A0\"}", "{\"realName\":\"\\u2007\"}",
			"{\"realName\":\"\\u202F\"}" })
	void 실명이_비면_400이다(String json) throws Exception {
		expectNameError(json, EMPTY_REASON);
	}

	@ParameterizedTest
	@ValueSource(strings = { "{\"realName\":\"가나다라마바사아자차카타파하가나다라마바사\"}",
			"{\"realName\":\" 가나다라마바사아자차카타파하가나다라마바사 \"}" })
	void 실명이_20자를_넘으면_400이다(String json) throws Exception {
		expectNameError(json, TOO_LONG_REASON);
	}

	private void expectNameError(String json, String reason) throws Exception {
		long id = user("COACHEE", "NAME_REQUIRED", null);

		setName(id, json)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.message").value(ErrorCode.VALIDATION_ERROR.getMessage()))
				.andExpect(jsonPath("$.fieldErrors.length()").value(1))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("realName"))
				.andExpect(jsonPath("$.fieldErrors[0].reason").value(reason));

		assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, id))
				.isEqualTo("NAME_REQUIRED");
	}

	@ParameterizedTest
	@ValueSource(strings = { "{\"realName\":\"\\u0000\"}", "{\"realName\":\"김\\u0000민지\"}",
			"{\"realName\":\"김\\n민지\"}", "{\"realName\":\"김\\t민지\"}", "{\"realName\":\"\\u200B\"}",
			"{\"realName\":\"김\\u200B민지\"}", "{\"realName\":\"\\u3164\"}", "{\"realName\":\"김\\u3164민지\"}",
			"{\"realName\":\"김\\u115F민지\"}", "{\"realName\":\"김\\u1160민지\"}", "{\"realName\":\"김\\uFFA0민지\"}",
			"{\"realName\":\"김\\u2028민지\"}", "{\"realName\":\"김\\u2029민지\"}",
			// 계획 글과 달리 실명에는 ZWJ 이모지와 태그 글자도 받지 않는다
			"{\"realName\":\"김민지\\uD83C\\uDFC3\\u200D\\u2642\\uFE0F\"}",
			"{\"realName\":\"김\\uDB40\\uDC67민지\"}" })
	void 실명에_보이지_않는_글자가_있으면_400이다(String json) throws Exception {
		long id = user("COACHEE", "NAME_REQUIRED", null);

		setName(id, json)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.message").value(ErrorCode.VALIDATION_ERROR.getMessage()))
				.andExpect(jsonPath("$.fieldErrors.length()").value(1))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("realName"))
				.andExpect(jsonPath("$.fieldErrors[0].reason").value("보이지 않는 글자는 쓸 수 없어요"));

		assertThat(jdbc.queryForMap("SELECT real_name, status FROM users WHERE id = ?", id))
				.containsEntry("real_name", null).containsEntry("status", "NAME_REQUIRED");
	}

	@Test
	void 실명이_21자이고_보이지_않는_글자도_있으면_오류_두_개를_준다() throws Exception {
		long id = user("COACHEE", "NAME_REQUIRED", null);

		setName(id, "{\"realName\":\"가나다라마바사아자차카\\u200B타파하가나다라마바사\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.fieldErrors.length()").value(2))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("realName"))
				.andExpect(jsonPath("$.fieldErrors[0].reason").value("보이지 않는 글자는 쓸 수 없어요"))
				.andExpect(jsonPath("$.fieldErrors[1].field").value("realName"))
				.andExpect(jsonPath("$.fieldErrors[1].reason").value(TOO_LONG_REASON));

		assertThat(jdbc.queryForMap("SELECT real_name, status FROM users WHERE id = ?", id))
				.containsEntry("real_name", null).containsEntry("status", "NAME_REQUIRED");
	}

	// JSON 숫자도 문자열로 받아 저장한다 (2-3 refreshToken과 같은 결정)
	@Test
	void 숫자_실명은_문자열로_저장한다() throws Exception {
		long id = user("COACHEE", "NAME_REQUIRED", null);

		setName(id, "{\"realName\":123}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.realName").value("123"));

		assertThat(jdbc.queryForObject("SELECT real_name FROM users WHERE id = ?", String.class, id))
				.isEqualTo("123");
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "{", "[]" })
	void 본문이_없거나_깨졌으면_400이다(String json) throws Exception {
		expectError(setName(user("COACHEE", "NAME_REQUIRED", null), json), ErrorCode.VALIDATION_ERROR);
	}

	@ParameterizedTest
	@CsvSource({ "COACHEE,PENDING,김민지", "COACHEE,ACTIVE,김민지", "COACH,ACTIVE,코치" })
	void 이미_실명이_있으면_409다(String role, String status, String name) throws Exception {
		long id = user(role, status, name);

		expectError(setName(id, "{\"realName\":\"다른이름\"}"), ErrorCode.NAME_ALREADY_SET);

		assertThat(jdbc.queryForMap("SELECT real_name, status FROM users WHERE id = ?", id))
				.containsEntry("real_name", name).containsEntry("status", status);
	}

	@Test
	void 두_번_보내면_두_번째는_409다() throws Exception {
		long id = user("COACHEE", "NAME_REQUIRED", null);

		setName(id, "{\"realName\":\"김민지\"}").andExpect(status().isOk());
		expectError(setName(id, "{\"realName\":\"김민지\"}"), ErrorCode.NAME_ALREADY_SET);
	}

	@Test
	void 자세한_로그에도_실명이_남지_않는다(CapturedOutput output) throws Exception {
		loggingSystem.setLogLevel("org.springframework.web", LogLevel.TRACE);
		long id = user("COACHEE", "NAME_REQUIRED", null);

		setName(id, "{\"realName\":\"비밀이름\"}").andExpect(status().isOk());
		mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, bearer(id)))
				.andExpect(status().isOk());

		assertThat(output).contains("UpdateNameRequest[실명 숨김]").contains("UserResponse[");
		assertThat(output).doesNotContain("비밀이름");
	}

	@Test
	void 탈퇴하면_204이고_그_사람의_토큰은_모두_401이다() throws Exception {
		long id = user("COACHEE", "ACTIVE", "김민지");
		IssuedTokens tokens = tokenService.issue(id);

		mockMvc.perform(delete("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.accessToken()))
				.andExpect(status().isNoContent())
				.andExpect(content().string(""));

		expectError(mockMvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON)
				.content("{\"refreshToken\":\"" + tokens.refreshToken() + "\"}")), ErrorCode.INVALID_REFRESH_TOKEN);
		expectError(mockMvc.perform(get("/api/users/me")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.accessToken())), ErrorCode.UNAUTHORIZED);
		expectError(mockMvc.perform(delete("/api/users/me")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.accessToken())), ErrorCode.UNAUTHORIZED);
	}

	@ParameterizedTest
	@CsvSource({ "COACH,ACTIVE,코치,COACH_CANNOT_WITHDRAW", "COACHEE,PENDING,김민지,SIGNUP_NOT_APPROVED",
			"COACHEE,NAME_REQUIRED,,SIGNUP_NOT_APPROVED" })
	void 코치와_승인_전_사용자는_탈퇴하지_못한다(String role, String status, String name, ErrorCode expected)
			throws Exception {
		long id = user(role, status, name);

		expectError(mockMvc.perform(delete("/api/users/me").header(HttpHeaders.AUTHORIZATION, bearer(id))), expected);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE id = ?", Integer.class, id)).isOne();
	}

	@Test
	void 토큰_없이_탈퇴하면_401이다() throws Exception {
		expectError(mockMvc.perform(delete("/api/users/me")), ErrorCode.UNAUTHORIZED);
	}

	private ResultActions setName(long id, String json) throws Exception {
		return mockMvc.perform(put("/api/users/me/name")
				.header(HttpHeaders.AUTHORIZATION, bearer(id))
				.contentType(MediaType.APPLICATION_JSON)
				.content(json));
	}

	private String bearer(long id) {
		return "Bearer " + accessTokenProvider.issue(id);
	}

	private long user(String role, String status, String realName) {
		return jdbc.queryForObject("""
				INSERT INTO users (role, status, real_name, provider, provider_user_id, created_at, updated_at)
				VALUES (?, ?, ?, 'KAKAO', gen_random_uuid()::text, now(), now()) RETURNING id""",
				Long.class, role, status, realName);
	}

	private void expectError(ResultActions result, ErrorCode code) throws Exception {
		result.andExpect(status().is(code.getStatus().value()))
				.andExpect(jsonPath("$.code").value(code.name()))
				.andExpect(jsonPath("$.message").value(code.getMessage()))
				.andExpect(jsonPath("$.fieldErrors").isEmpty());
	}

}
