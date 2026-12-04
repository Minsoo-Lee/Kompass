package com.kompass.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.kompass.auth.dto.IssuedTokens;
import com.kompass.auth.repository.RefreshTokenStore;
import com.kompass.global.security.AccessTokenProvider;

/** 액세스 토큰과 리프레시 토큰을 발급한다. */
// 리프레시 토큰의 원문은 응답으로만 나간다. 저장하거나 로그에 남기지 않는다
@Service
public class TokenService {

	private static final Duration REFRESH_LIFETIME = Duration.ofDays(30);

	private static final int REFRESH_BYTES = 32;

	private final AccessTokenProvider accessTokenProvider;

	private final RefreshTokenStore refreshTokenStore;

	private final Clock clock;

	private final SecureRandom random = new SecureRandom();

	TokenService(AccessTokenProvider accessTokenProvider, RefreshTokenStore refreshTokenStore, Clock clock) {
		this.accessTokenProvider = accessTokenProvider;
		this.refreshTokenStore = refreshTokenStore;
		this.clock = clock;
	}

	@Transactional
	public IssuedTokens issue(Long userId) {
		String refreshToken = newRefreshToken();
		OffsetDateTime expiresAt = OffsetDateTime.now(clock).truncatedTo(ChronoUnit.MICROS).plus(REFRESH_LIFETIME);
		refreshTokenStore.save(userId, hash(refreshToken), expiresAt);
		return new IssuedTokens(accessTokenProvider.issue(userId), refreshToken);
	}

	private String newRefreshToken() {
		byte[] bytes = new byte[REFRESH_BYTES];
		random.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	private static String hash(String token) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		}
		catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException(exception);
		}
	}

}
