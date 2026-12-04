package com.kompass.global.security;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.kompass.global.error.ErrorCode;

/** 액세스 토큰(JWT)을 발급하고 확인한다. */
// 토큰에는 사용자 ID만 담는다. 역할과 상태는 요청마다 DB에서 읽는다
@Component
public class AccessTokenProvider {

	private static final Duration LIFETIME = Duration.ofMinutes(30);

	private static final MacAlgorithm ALGORITHM = MacAlgorithm.HS256;

	// HS256은 키가 256비트(32바이트) 이상이어야 한다
	private static final int MIN_SECRET_BYTES = 32;

	private final Clock clock;

	private final NimbusJwtEncoder encoder;

	private final NimbusJwtDecoder decoder;

	AccessTokenProvider(@Value("${JWT_SECRET:}") String secret, Clock clock) {
		SecretKey key = toKey(secret);
		this.clock = clock;
		this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
		this.decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(ALGORITHM).build();
		// 기본 만료 검사는 60초를 봐주고 만료 시각이 없어도 통과시킨다. 끄고 verify에서 직접 본다
		this.decoder.setJwtValidator(token -> OAuth2TokenValidatorResult.success());
	}

	public String issue(Long userId) {
		// 토큰의 시각은 초 단위다
		Instant now = clock.instant().truncatedTo(ChronoUnit.SECONDS);
		JwtClaimsSet claims = JwtClaimsSet.builder()
				.subject(userId.toString())
				.issuedAt(now)
				.expiresAt(now.plus(LIFETIME))
				.build();
		JwsHeader header = JwsHeader.with(ALGORITHM).build();
		return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
	}

	/** 토큰이 맞으면 사용자 ID를 돌려준다. 서명을 먼저 보므로 서명이 틀린 토큰은 만료로 답하지 않는다. */
	Long verify(String token) throws AccessTokenException {
		Jwt jwt;
		Long userId;
		try {
			jwt = decoder.decode(token);
			userId = Long.valueOf(jwt.getSubject());
		}
		catch (JwtException | NumberFormatException exception) {
			throw new AccessTokenException(ErrorCode.UNAUTHORIZED);
		}
		Instant expiresAt = jwt.getExpiresAt();
		if (expiresAt == null) {
			throw new AccessTokenException(ErrorCode.UNAUTHORIZED);
		}
		if (!clock.instant().isBefore(expiresAt)) {
			throw new AccessTokenException(ErrorCode.TOKEN_EXPIRED);
		}
		return userId;
	}

	// 오류 문구에 키 값을 넣지 않는다
	private static SecretKey toKey(String secret) {
		if (!StringUtils.hasText(secret)) {
			throw new IllegalStateException("환경 변수가 없습니다: JWT_SECRET");
		}
		byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
		if (bytes.length < MIN_SECRET_BYTES) {
			throw new IllegalStateException("JWT_SECRET이 너무 짧습니다. " + MIN_SECRET_BYTES + "바이트 이상이어야 합니다");
		}
		return new SecretKeySpec(bytes, "HmacSHA256");
	}

}
