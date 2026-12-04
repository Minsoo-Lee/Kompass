package com.kompass.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.kompass.global.error.ErrorCode;
import com.kompass.support.RandomJwtSecret;

/** 액세스 토큰의 발급과 확인을 고정된 시각으로 시험한다. */
class AccessTokenProviderTest {

	private static final Instant NOW = Instant.parse("2026-11-25T12:30:00Z");

	// HS512로도 서명해 볼 수 있게 64바이트가 넘는 키를 쓴다
	private final String secret = RandomJwtSecret.generate() + RandomJwtSecret.generate();

	private final AccessTokenProvider provider = providerAt(NOW);

	@Test
	void 발급한_토큰에서_사용자_ID를_읽는다() throws Exception {
		assertThat(provider.verify(provider.issue(7L))).isEqualTo(7L);
	}

	@Test
	void 토큰에는_사용자_ID와_두_시각만_있고_HS256으로_서명한다() throws Exception {
		SignedJWT jwt = SignedJWT.parse(provider.issue(7L));

		assertThat(jwt.getHeader().getAlgorithm()).isEqualTo(JWSAlgorithm.HS256);
		assertThat(jwt.getJWTClaimsSet().getClaims()).containsOnlyKeys("sub", "iat", "exp");
		assertThat(jwt.getJWTClaimsSet().getIssueTime().toInstant()).isEqualTo(NOW);
		assertThat(jwt.getJWTClaimsSet().getExpirationTime().toInstant()).isEqualTo(NOW.plusSeconds(1800));
	}

	@Test
	void 만료_30분_직전까지는_쓸_수_있다() throws Exception {
		String token = provider.issue(7L);

		assertThat(providerAt(NOW.plusSeconds(1800).minusNanos(1)).verify(token)).isEqualTo(7L);
	}

	@ParameterizedTest
	@ValueSource(longs = { 1800, 1801, 864000 })
	void 만료_30분_정각부터는_만료다(long seconds) {
		expectError(providerAt(NOW.plusSeconds(seconds)), provider.issue(7L), ErrorCode.TOKEN_EXPIRED);
	}

	@ParameterizedTest
	@ValueSource(longs = { 60, -60 })
	void 서명이_틀린_토큰은_만료됐어도_잘못된_토큰이다(long secondsToExpiry) throws Exception {
		String token = sign(JWSAlgorithm.HS256, RandomJwtSecret.generate(), claims(secondsToExpiry));

		expectError(provider, token, ErrorCode.UNAUTHORIZED);
	}

	@Test
	void 내용을_바꾼_토큰은_잘못된_토큰이다() {
		String[] mine = provider.issue(7L).split("\\.");
		String[] other = provider.issue(8L).split("\\.");

		expectError(provider, mine[0] + "." + other[1] + "." + mine[2], ErrorCode.UNAUTHORIZED);
	}

	@Test
	void 서명이_없는_alg_none_토큰은_잘못된_토큰이다() {
		expectError(provider, new PlainJWT(claims(60)).serialize(), ErrorCode.UNAUTHORIZED);
	}

	@ParameterizedTest
	@ValueSource(strings = { "HS384", "HS512" })
	void 같은_키라도_다른_알고리즘이면_잘못된_토큰이다(String algorithm) throws Exception {
		expectError(provider, sign(JWSAlgorithm.parse(algorithm), secret, claims(60)), ErrorCode.UNAUTHORIZED);
	}

	// 위 시험들이 다른 이유로 실패한 것이 아님을 확인한다
	@Test
	void 같은_방법으로_만든_HS256_토큰은_통과한다() throws Exception {
		assertThat(provider.verify(sign(JWSAlgorithm.HS256, secret, claims(60)))).isEqualTo(7L);
	}

	@Test
	void 만료_시각이_없으면_잘못된_토큰이다() throws Exception {
		JWTClaimsSet claims = new JWTClaimsSet.Builder().subject("7").issueTime(Date.from(NOW)).build();

		expectError(provider, sign(JWSAlgorithm.HS256, secret, claims), ErrorCode.UNAUTHORIZED);
	}

	@ParameterizedTest
	@NullSource
	@ValueSource(strings = { "", "abc" })
	void 사용자_ID가_숫자가_아니면_잘못된_토큰이다(String subject) throws Exception {
		JWTClaimsSet claims = new JWTClaimsSet.Builder(claims(60)).subject(subject).build();

		expectError(provider, sign(JWSAlgorithm.HS256, secret, claims), ErrorCode.UNAUTHORIZED);
	}

	@ParameterizedTest
	@ValueSource(strings = { "", " ", "abc", "a.b.c", "a.b.c.d.e" })
	void 형식이_틀리면_잘못된_토큰이다(String token) {
		expectError(provider, token, ErrorCode.UNAUTHORIZED);
	}

	@ParameterizedTest
	@ValueSource(strings = { "", " ", "                                        " })
	void 서명_키가_없거나_공백이면_시작을_멈춘다(String blank) {
		assertThatThrownBy(() -> new AccessTokenProvider(blank, Clock.systemUTC()))
				.isInstanceOf(IllegalStateException.class)
				.hasMessage("환경 변수가 없습니다: JWT_SECRET");
	}

	@Test
	void 서명_키가_32바이트보다_짧으면_값을_보이지_않고_시작을_멈춘다() {
		String random = RandomJwtSecret.generate();
		String tooShort = random.substring(0, 31);

		assertThatThrownBy(() -> new AccessTokenProvider(tooShort, Clock.systemUTC()))
				.isInstanceOf(IllegalStateException.class)
				.hasMessage("JWT_SECRET이 너무 짧습니다. 32바이트 이상이어야 합니다")
				.hasNoCause();
		assertThatCode(() -> new AccessTokenProvider(random.substring(0, 32), Clock.systemUTC()))
				.doesNotThrowAnyException();
	}

	private AccessTokenProvider providerAt(Instant now) {
		return new AccessTokenProvider(secret, Clock.fixed(now, ZoneId.of("Asia/Seoul")));
	}

	private JWTClaimsSet claims(long secondsToExpiry) {
		return new JWTClaimsSet.Builder()
				.subject("7")
				.issueTime(Date.from(NOW.minusSeconds(600)))
				.expirationTime(Date.from(NOW.plusSeconds(secondsToExpiry)))
				.build();
	}

	private String sign(JWSAlgorithm algorithm, String key, JWTClaimsSet claims) throws JOSEException {
		SignedJWT jwt = new SignedJWT(new JWSHeader(algorithm), claims);
		jwt.sign(new MACSigner(key.getBytes(StandardCharsets.UTF_8)));
		return jwt.serialize();
	}

	private void expectError(AccessTokenProvider target, String token, ErrorCode code) {
		assertThatThrownBy(() -> target.verify(token))
				.isInstanceOfSatisfying(AccessTokenException.class,
						exception -> assertThat(exception.getErrorCode()).isEqualTo(code));
	}

}
