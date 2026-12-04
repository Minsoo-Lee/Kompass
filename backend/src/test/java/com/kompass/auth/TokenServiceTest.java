package com.kompass.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Date;

import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.kompass.auth.dto.IssuedTokens;
import com.kompass.auth.service.TokenService;
import com.kompass.support.IntegrationTest;
import com.kompass.user.domain.SocialProvider;
import com.kompass.user.domain.User;
import com.kompass.user.service.UserRegistrationService;

/** 테스트 로그인 없이(local이 아닐 때) 토큰이 발급되는지 시험한다. 소셜 로그인이 이 길을 쓴다. */
@IntegrationTest
class TokenServiceTest {

	private static final Instant NOW = Instant.parse("2026-11-30T12:30:00Z");

	@MockitoBean
	private Clock clock;

	@Autowired
	private TokenService tokenService;

	@Autowired
	private UserRegistrationService userRegistrationService;

	@Autowired
	private JdbcTemplate jdbc;

	@AfterEach
	void 사용자를_지운다() {
		jdbc.update("DELETE FROM users");
	}

	@Test
	void 액세스는_30분_리프레시는_30일이고_원문은_저장하지_않는다() throws Exception {
		Mockito.when(clock.getZone()).thenReturn(ZoneId.of("Asia/Seoul"));
		Mockito.when(clock.instant()).thenReturn(NOW);
		User user = userRegistrationService.findOrCreate(SocialProvider.GOOGLE, "token");

		IssuedTokens tokens = tokenService.issue(user.getId());

		JWTClaimsSet claims = SignedJWT.parse(tokens.accessToken()).getJWTClaimsSet();
		assertThat(claims.getSubject()).isEqualTo(user.getId().toString());
		assertThat(claims.getExpirationTime()).isEqualTo(Date.from(NOW.plusSeconds(30 * 60)));
		assertThat(jdbc.queryForObject("SELECT user_id FROM refresh_tokens WHERE expires_at = '2026-12-30T21:30:00+09:00'",
				Long.class)).isEqualTo(user.getId());
		assertThat(jdbc.queryForObject("SELECT token_hash FROM refresh_tokens", String.class))
				.matches("[0-9a-f]{64}").isNotEqualTo(tokens.refreshToken());
	}

}
