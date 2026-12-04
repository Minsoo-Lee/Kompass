package com.kompass.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Date;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;
import jakarta.servlet.Filter;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.kompass.global.error.ErrorCode;
import com.kompass.support.IntegrationTest;
import com.kompass.support.RandomJwtSecret;

/** 액세스 토큰으로 요청한 사람을 알아보는지 시험한다. */
@IntegrationTest
@Import(JwtAuthenticationTest.SampleController.class)
class JwtAuthenticationTest {

	private static final Instant NOW = Instant.parse("2026-11-25T12:30:00Z");

	@MockitoBean
	private Clock clock;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private AccessTokenProvider accessTokenProvider;

	@Autowired
	private Environment environment;

	@Autowired
	private ApplicationContext context;

	private long userId;

	@BeforeEach
	void 시계를_고정하고_사용자를_넣는다() {
		Mockito.when(clock.getZone()).thenReturn(ZoneId.of("Asia/Seoul"));
		Mockito.when(clock.instant()).thenReturn(NOW);
		userId = jdbc.queryForObject("""
				INSERT INTO users (role, status, real_name, provider, provider_user_id, created_at, updated_at)
				VALUES ('COACHEE', 'ACTIVE', '김민지', 'KAKAO', 'jwt', now(), now()) RETURNING id""", Long.class);
	}

	@AfterEach
	void 사용자를_지운다() {
		jdbc.update("DELETE FROM users");
	}

	@ParameterizedTest
	@ValueSource(strings = { "Bearer ", "bearer " })
	void 컨트롤러가_지금_사용자를_받는다(String scheme) throws Exception {
		mockMvc.perform(get("/sample/me").header(HttpHeaders.AUTHORIZATION, scheme + token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(userId))
				.andExpect(jsonPath("$.role").value("COACHEE"))
				.andExpect(jsonPath("$.status").value("ACTIVE"));
	}

	@Test
	void 토큰이_없으면_UNAUTHORIZED다() throws Exception {
		expectError(mockMvc.perform(get("/sample/me")), ErrorCode.UNAUTHORIZED);
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "Bearer", "Bearer ", "Bearer abc", "Bearer a.b.c", "Basic dGVzdDp0ZXN0" })
	void 형식이_틀리면_UNAUTHORIZED다(String header) throws Exception {
		expectError(mockMvc.perform(get("/sample/me").header(HttpHeaders.AUTHORIZATION, header)),
				ErrorCode.UNAUTHORIZED);
	}

	@Test
	void Bearer_없이_토큰만_보내면_UNAUTHORIZED다() throws Exception {
		expectError(mockMvc.perform(get("/sample/me").header(HttpHeaders.AUTHORIZATION, token())),
				ErrorCode.UNAUTHORIZED);
	}

	@ParameterizedTest
	@ValueSource(longs = { 60, -60 })
	void 서명이_틀리면_만료됐어도_UNAUTHORIZED다(long secondsToExpiry) throws Exception {
		expectError(me(sign(RandomJwtSecret.generate(), claims(secondsToExpiry))), ErrorCode.UNAUTHORIZED);
	}

	@Test
	void alg_none이면_UNAUTHORIZED다() throws Exception {
		expectError(me(new PlainJWT(claims(60)).serialize()), ErrorCode.UNAUTHORIZED);
	}

	@Test
	void 만료_시각이_없으면_UNAUTHORIZED다() throws Exception {
		JWTClaimsSet claims = new JWTClaimsSet.Builder().subject(Long.toString(userId)).build();

		expectError(me(sign(environment.getRequiredProperty("JWT_SECRET"), claims)), ErrorCode.UNAUTHORIZED);
	}

	@Test
	void 만료_30분_직전까지는_쓸_수_있다() throws Exception {
		String token = token();
		Mockito.when(clock.instant()).thenReturn(NOW.plusSeconds(1800).minusNanos(1));

		me(token).andExpect(status().isOk());
	}

	@Test
	void 만료_30분_정각부터는_TOKEN_EXPIRED다() throws Exception {
		String token = token();
		Mockito.when(clock.instant()).thenReturn(NOW.plusSeconds(1800));

		expectError(me(token), ErrorCode.TOKEN_EXPIRED);
	}

	@Test
	void 없는_사용자면_UNAUTHORIZED다() throws Exception {
		String token = token();
		jdbc.update("DELETE FROM users WHERE id = ?", userId);

		expectError(me(token), ErrorCode.UNAUTHORIZED);
	}

	@Test
	void 지운_사용자면_UNAUTHORIZED다() throws Exception {
		jdbc.update("UPDATE users SET deleted_at = now() WHERE id = ?", userId);

		expectError(me(token()), ErrorCode.UNAUTHORIZED);
	}

	@Test
	void 역할과_상태가_바뀌면_같은_토큰에_바로_반영된다() throws Exception {
		String token = token();

		jdbc.update("UPDATE users SET status = 'PENDING' WHERE id = ?", userId);
		expectError(me(token), ErrorCode.SIGNUP_NOT_APPROVED);

		jdbc.update("UPDATE users SET status = 'ACTIVE' WHERE id = ?", userId);
		me(token).andExpect(status().isOk());

		jdbc.update("UPDATE users SET role = 'COACH' WHERE id = ?", userId);
		me(token).andExpect(jsonPath("$.role").value("COACH"));
	}

	@Test
	void 만료된_토큰이_붙어_와도_공개_주소는_열려_있다() throws Exception {
		String token = token();
		Mockito.when(clock.instant()).thenReturn(NOW.plusSeconds(3600));

		expectOpen(token);
	}

	@Test
	void 잘못된_토큰이나_지운_사용자의_토큰이_붙어_와도_공개_주소는_열려_있다() throws Exception {
		expectOpen("abc");
		expectOpen(sign(RandomJwtSecret.generate(), claims(60)));
		jdbc.update("UPDATE users SET deleted_at = now() WHERE id = ?", userId);
		expectOpen(token());
	}

	@Test
	void JWT_필터는_빈이_아니라서_보안_필터_밖에_등록되지_않는다() {
		assertThat(context.getBeansOfType(Filter.class).values())
				.noneMatch(JwtAuthenticationFilter.class::isInstance);
	}

	private void expectOpen(String token) throws Exception {
		mockMvc.perform(get("/actuator/health").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk());
		for (String path : new String[] { "/api/auth/refresh", "/api/auth/kakao" }) {
			int status = mockMvc.perform(post(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
					.andReturn().getResponse().getStatus();
			assertThat(status).isNotIn(401, 403);
		}
	}

	private ResultActions me(String token) throws Exception {
		return mockMvc.perform(get("/sample/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
	}

	private String token() {
		return accessTokenProvider.issue(userId);
	}

	private JWTClaimsSet claims(long secondsToExpiry) {
		return new JWTClaimsSet.Builder()
				.subject(Long.toString(userId))
				.issueTime(Date.from(NOW.minusSeconds(600)))
				.expirationTime(Date.from(NOW.plusSeconds(secondsToExpiry)))
				.build();
	}

	private String sign(String key, JWTClaimsSet claims) throws JOSEException {
		SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
		jwt.sign(new MACSigner(key.getBytes(StandardCharsets.UTF_8)));
		return jwt.serialize();
	}

	private void expectError(ResultActions result, ErrorCode code) throws Exception {
		result.andExpect(status().is(code.getStatus().value()))
				.andExpect(content().contentType(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.length()").value(3))
				.andExpect(jsonPath("$.code").value(code.name()))
				.andExpect(jsonPath("$.message").value(code.getMessage()))
				.andExpect(jsonPath("$.fieldErrors").isArray())
				.andExpect(jsonPath("$.fieldErrors").isEmpty());
	}

	@RestController
	static class SampleController {

		@GetMapping("/sample/me")
		LoginUser me(@AuthenticationPrincipal LoginUser user) {
			return user;
		}

	}

}
