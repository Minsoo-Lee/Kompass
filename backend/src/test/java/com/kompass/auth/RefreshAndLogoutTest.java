package com.kompass.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

import com.nimbusds.jwt.SignedJWT;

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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.kompass.auth.dto.IssuedTokens;
import com.kompass.auth.service.TokenService;
import com.kompass.global.error.ErrorCode;
import com.kompass.support.IntegrationTest;

/** 토큰 갱신과 로그아웃을 실제 토큰으로 처음부터 끝까지 시험한다. */
@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class RefreshAndLogoutTest {

	private static final Instant NOW = Instant.parse("2026-11-30T12:30:00Z");

	private static final Duration REFRESH_LIFETIME = Duration.ofDays(30);

	private static final String REASON = "리프레시 토큰을 보내 주세요";

	@MockitoBean
	private Clock clock;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private TokenService tokenService;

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
	void 갱신하면_새_토큰_두_개를_주고_이전_행을_지운다() throws Exception {
		long userId = user("COACHEE", "ACTIVE");
		IssuedTokens old = tokenService.issue(userId);
		setNow(NOW.plusSeconds(60));

		JsonNode body = refreshed(old.refreshToken());

		assertThat(body.propertyNames()).containsExactlyInAnyOrder("accessToken", "refreshToken");
		assertThat(body.get("refreshToken").asString()).isNotEqualTo(old.refreshToken());
		SignedJWT access = SignedJWT.parse(body.get("accessToken").asString());
		assertThat(access.getJWTClaimsSet().getSubject()).isEqualTo(String.valueOf(userId));
		assertThat(access.getJWTClaimsSet().getExpirationTime()).isEqualTo(Date.from(NOW.plusSeconds(60 + 30 * 60)));
		assertThat(refreshCount(userId)).isEqualTo(1);
		// 새 토큰은 그때부터 다시 30일이다
		assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens WHERE expires_at = '2026-12-30T21:31:00+09:00'",
				Integer.class)).isEqualTo(1);
	}

	@Test
	void 새_토큰으로_다시_갱신되고_이전_토큰은_401이다() throws Exception {
		String old = tokenService.issue(user("COACHEE", "ACTIVE")).refreshToken();
		String next = refreshed(old).get("refreshToken").asString();

		expectError(refresh(old), ErrorCode.INVALID_REFRESH_TOKEN);
		refresh(next).andExpect(status().isOk());
	}

	@Test
	void 없는_토큰과_변형한_토큰은_401이다() throws Exception {
		String token = tokenService.issue(user("COACHEE", "ACTIVE")).refreshToken();

		expectError(refresh("nothing"), ErrorCode.INVALID_REFRESH_TOKEN);
		expectError(refresh(token + " "), ErrorCode.INVALID_REFRESH_TOKEN);
		// 저장된 해시를 그대로 내도 쓸 수 없다
		expectError(refresh(jdbc.queryForObject("SELECT token_hash FROM refresh_tokens", String.class)),
				ErrorCode.INVALID_REFRESH_TOKEN);
		expectError(refresh("\\u0000"), ErrorCode.INVALID_REFRESH_TOKEN);
	}

	@Test
	void 만료_직전까지_되고_만료_시각부터_401이다() throws Exception {
		long userId = user("COACHEE", "ACTIVE");
		String first = tokenService.issue(userId).refreshToken();
		String second = tokenService.issue(userId).refreshToken();

		setNow(NOW.plus(REFRESH_LIFETIME));
		expectError(refresh(first), ErrorCode.INVALID_REFRESH_TOKEN);
		setNow(NOW.plus(REFRESH_LIFETIME).plusSeconds(1));
		expectError(refresh(first), ErrorCode.INVALID_REFRESH_TOKEN);
		setNow(NOW.plus(REFRESH_LIFETIME).minusNanos(1));
		refresh(second).andExpect(status().isOk());
	}

	@ParameterizedTest
	@ValueSource(strings = { "{}", "{\"refreshToken\":null}", "{\"refreshToken\":\"\"}", "{\"refreshToken\":\"  \"}" })
	void 리프레시_토큰이_비어_있으면_400이고_이유를_알려_준다(String json) throws Exception {
		expectBlank(send("/api/auth/refresh", null, json));
		expectBlank(send("/api/auth/logout", loginActive(), json));
	}

	@Test
	void 본문이_없거나_깨졌으면_400이다() throws Exception {
		String access = loginActive();

		for (String json : new String[] { "", "{" }) {
			expectError(send("/api/auth/refresh", null, json), ErrorCode.VALIDATION_ERROR);
			expectError(send("/api/auth/logout", access, json), ErrorCode.VALIDATION_ERROR);
		}
	}

	@ParameterizedTest
	@CsvSource({ "COACHEE,NAME_REQUIRED", "COACHEE,PENDING", "COACH,ACTIVE" })
	void 승인_전_사용자와_코치도_갱신한다(String role, String status) throws Exception {
		refresh(tokenService.issue(user(role, status)).refreshToken()).andExpect(status().isOk());
	}

	@Test
	void 만료되거나_잘못된_액세스_토큰을_달아도_갱신한다() throws Exception {
		IssuedTokens tokens = tokenService.issue(user("COACHEE", "ACTIVE"));
		setNow(NOW.plus(Duration.ofMinutes(31)));
		// 이 액세스 토큰은 실제로 만료됐다
		expectError(logout(tokens.accessToken(), tokens.refreshToken()), ErrorCode.TOKEN_EXPIRED);

		ResultActions result = send("/api/auth/refresh", tokens.accessToken(), json(tokens.refreshToken()))
				.andExpect(status().isOk());

		String next = body(result).get("refreshToken").asString();
		send("/api/auth/refresh", "broken", json(next)).andExpect(status().isOk());
	}

	@Test
	void 소프트_삭제된_사용자는_갱신하지_못한다() throws Exception {
		long userId = user("COACHEE", "ACTIVE");
		String token = tokenService.issue(userId).refreshToken();
		jdbc.update("UPDATE users SET deleted_at = now() WHERE id = ?", userId);

		expectError(refresh(token), ErrorCode.INVALID_REFRESH_TOKEN);
		assertThat(refreshCount(userId)).isEqualTo(1);
	}

	@ParameterizedTest
	@ValueSource(strings = { "COACHEE", "COACH" })
	void 로그아웃하면_이_기기의_두_행만_지운다(String role) throws Exception {
		long userId = user(role, "ACTIVE");
		IssuedTokens phone = tokenService.issue(userId);
		IssuedTokens tablet = tokenService.issue(userId);
		device(userId, "phone");
		device(userId, "tablet");

		logout(phone.accessToken(), phone.refreshToken(), "phone")
				.andExpect(status().isNoContent()).andExpect(content().string(""));

		expectError(refresh(phone.refreshToken()), ErrorCode.INVALID_REFRESH_TOKEN);
		refresh(tablet.refreshToken()).andExpect(status().isOk());
		assertThat(devices()).containsExactly("tablet");
	}

	@Test
	void 남의_리프레시_토큰과_알림_토큰은_지우지_않는다() throws Exception {
		long other = user("COACHEE", "ACTIVE");
		String otherToken = tokenService.issue(other).refreshToken();
		device(other, "other");

		logout(loginActive(), otherToken, "other").andExpect(status().isNoContent());

		assertThat(devices()).containsExactly("other");
		refresh(otherToken).andExpect(status().isOk());
	}

	@ParameterizedTest
	@ValueSource(strings = { "", ",\"expoPushToken\":null", ",\"expoPushToken\":\"\"" })
	void 알림_토큰이_없으면_리프레시_토큰만_지운다(String expo) throws Exception {
		long userId = user("COACHEE", "ACTIVE");
		IssuedTokens tokens = tokenService.issue(userId);
		device(userId, "phone");

		send("/api/auth/logout", tokens.accessToken(), "{\"refreshToken\":\"" + tokens.refreshToken() + "\"" + expo + "}")
				.andExpect(status().isNoContent());

		assertThat(refreshCount(userId)).isZero();
		assertThat(devices()).containsExactly("phone");
	}

	// JSON에 적을 수 있지만 DB에는 저장할 수 없는 글자도 있다
	@ParameterizedTest
	@ValueSource(strings = { "nothing", "\\u0000", "\\ud800" })
	void 없는_알림_토큰이어도_204다(String expo) throws Exception {
		long userId = user("COACHEE", "ACTIVE");
		IssuedTokens tokens = tokenService.issue(userId);

		logout(tokens.accessToken(), tokens.refreshToken(), expo).andExpect(status().isNoContent());

		assertThat(refreshCount(userId)).isZero();
	}

	@Test
	void 두_번_로그아웃해도_204다() throws Exception {
		IssuedTokens tokens = tokenService.issue(user("COACHEE", "ACTIVE"));

		logout(tokens.accessToken(), tokens.refreshToken(), "phone").andExpect(status().isNoContent());
		logout(tokens.accessToken(), tokens.refreshToken(), "phone").andExpect(status().isNoContent());
	}

	@Test
	void 로그인하지_않으면_로그아웃은_401이다() throws Exception {
		String token = tokenService.issue(user("COACHEE", "ACTIVE")).refreshToken();

		expectError(logout(null, token), ErrorCode.UNAUTHORIZED);
		refresh(token).andExpect(status().isOk());
	}

	@ParameterizedTest
	@ValueSource(strings = { "NAME_REQUIRED", "PENDING" })
	void 승인_전이면_로그아웃은_403이고_행이_남는다(String status) throws Exception {
		long userId = user("COACHEE", status);
		IssuedTokens tokens = tokenService.issue(userId);

		expectError(logout(tokens.accessToken(), tokens.refreshToken()), ErrorCode.SIGNUP_NOT_APPROVED);
		assertThat(refreshCount(userId)).isEqualTo(1);
	}

	@Test
	void 자세한_로그를_켜도_토큰이_남지_않는다(CapturedOutput output) throws Exception {
		IssuedTokens tokens = tokenService.issue(user("COACHEE", "ACTIVE"));
		LoggingSystem logging = LoggingSystem.get(getClass().getClassLoader());
		logging.setLogLevel("org.springframework.web", LogLevel.TRACE);
		JsonNode next;
		try {
			next = refreshed(tokens.refreshToken());
			expectError(refresh(tokens.refreshToken()), ErrorCode.INVALID_REFRESH_TOKEN);
			logout(tokens.accessToken(), next.get("refreshToken").asString(), "push-secret")
					.andExpect(status().isNoContent());
		}
		finally {
			logging.setLogLevel("org.springframework.web", null);
		}

		assertThat(output).contains("토큰 숨김").doesNotContain(tokens.refreshToken(), "push-secret",
				next.get("refreshToken").asString(), next.get("accessToken").asString());
	}

	@Test
	void 아주_긴_값이어도_서버_오류가_나지_않는다() throws Exception {
		String longValue = "a".repeat(100_000);
		long userId = user("COACHEE", "ACTIVE");
		IssuedTokens tokens = tokenService.issue(userId);
		device(userId, "phone");

		expectError(refresh(longValue), ErrorCode.INVALID_REFRESH_TOKEN);
		logout(tokens.accessToken(), longValue).andExpect(status().isNoContent());
		assertThat(refreshCount(userId)).isEqualTo(1);
		logout(tokens.accessToken(), tokens.refreshToken(), longValue).andExpect(status().isNoContent());
		assertThat(refreshCount(userId)).isZero();
		assertThat(devices()).containsExactly("phone");
	}

	private void setNow(Instant now) {
		Mockito.when(clock.instant()).thenReturn(now);
	}

	private long user(String role, String status) {
		return jdbc.queryForObject("""
				INSERT INTO users (role, status, provider, provider_user_id, created_at, updated_at)
				VALUES (?, ?, 'KAKAO', gen_random_uuid()::text, now(), now()) RETURNING id""", Long.class, role, status);
	}

	private String loginActive() {
		return tokenService.issue(user("COACHEE", "ACTIVE")).accessToken();
	}

	private void device(long userId, String expoPushToken) {
		jdbc.update("""
				INSERT INTO device_tokens (user_id, expo_push_token, platform, created_at, updated_at)
				VALUES (?, ?, 'ANDROID', now(), now())""", userId, expoPushToken);
	}

	private List<String> devices() {
		return jdbc.queryForList("SELECT expo_push_token FROM device_tokens", String.class);
	}

	private int refreshCount(long userId) {
		return jdbc.queryForObject("SELECT count(*) FROM refresh_tokens WHERE user_id = ?", Integer.class, userId);
	}

	private ResultActions refresh(String refreshToken) throws Exception {
		return send("/api/auth/refresh", null, json(refreshToken));
	}

	private JsonNode refreshed(String refreshToken) throws Exception {
		return body(refresh(refreshToken).andExpect(status().isOk()));
	}

	private ResultActions logout(String accessToken, String refreshToken) throws Exception {
		return send("/api/auth/logout", accessToken, json(refreshToken));
	}

	private ResultActions logout(String accessToken, String refreshToken, String expoPushToken) throws Exception {
		return send("/api/auth/logout", accessToken,
				"{\"refreshToken\":\"" + refreshToken + "\",\"expoPushToken\":\"" + expoPushToken + "\"}");
	}

	private static String json(String refreshToken) {
		return "{\"refreshToken\":\"" + refreshToken + "\"}";
	}

	private ResultActions send(String path, String accessToken, String json) throws Exception {
		MockHttpServletRequestBuilder request = post(path).contentType(MediaType.APPLICATION_JSON).content(json);
		if (accessToken != null) {
			request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken);
		}
		return mockMvc.perform(request);
	}

	private JsonNode body(ResultActions result) throws Exception {
		return jsonMapper.readTree(result.andReturn().getResponse().getContentAsString());
	}

	private void expectBlank(ResultActions result) throws Exception {
		result.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.fieldErrors.length()").value(1))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("refreshToken"))
				.andExpect(jsonPath("$.fieldErrors[0].reason").value(REASON));
	}

	private void expectError(ResultActions result, ErrorCode code) throws Exception {
		result.andExpect(status().is(code.getStatus().value()))
				.andExpect(jsonPath("$.code").value(code.name()))
				.andExpect(jsonPath("$.message").value(code.getMessage()))
				.andExpect(jsonPath("$.fieldErrors").isEmpty());
	}

}
