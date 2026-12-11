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
import com.kompass.auth.repository.StoredRefreshToken;
import com.kompass.global.error.BusinessException;
import com.kompass.global.error.ErrorCode;
import com.kompass.global.security.AccessTokenProvider;
import com.kompass.user.repository.UserRepository;

/** 액세스 토큰과 리프레시 토큰을 발급하고, 갱신하고, 지운다. */
// 리프레시 토큰의 원문은 응답으로만 나간다. 저장하거나 로그에 남기지 않는다
@Service
public class TokenService {

	private static final Duration REFRESH_LIFETIME = Duration.ofDays(30);

	private static final int REFRESH_BYTES = 32;

	private final AccessTokenProvider accessTokenProvider;

	private final RefreshTokenStore refreshTokenStore;

	private final UserRepository userRepository;

	private final Clock clock;

	private final SecureRandom random = new SecureRandom();

	TokenService(AccessTokenProvider accessTokenProvider, RefreshTokenStore refreshTokenStore,
			UserRepository userRepository, Clock clock) {
		this.accessTokenProvider = accessTokenProvider;
		this.refreshTokenStore = refreshTokenStore;
		this.userRepository = userRepository;
		this.clock = clock;
	}

	/** 사용자가 이미 지워졌으면 401이다. */
	@Transactional
	public IssuedTokens issue(Long userId) {
		// 찾은 뒤 지워진 사용자에게 토큰 행을 넣으면 외래 키 오류(500)가 난다. 갱신과 같은 순서로 사용자부터 잡는다
		userRepository.lockAgainstDelete(userId).orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
		String refreshToken = newRefreshToken();
		OffsetDateTime expiresAt = OffsetDateTime.now(clock).truncatedTo(ChronoUnit.MICROS).plus(REFRESH_LIFETIME);
		refreshTokenStore.save(userId, hash(refreshToken), expiresAt);
		return new IssuedTokens(accessTokenProvider.issue(userId), refreshToken);
	}

	/** 새 토큰 두 개를 주고 이전 리프레시 토큰을 지운다. */
	@Transactional
	public IssuedTokens refresh(String refreshToken) {
		String tokenHash = hash(refreshToken);
		Long userId = refreshTokenStore.find(tokenHash)
				.filter(this::isAlive)
				// 토큰보다 사용자를 먼저 잡는다. 순서가 반대면 동시에 탈퇴할 때 서로 기다리다 오류가 난다
				.flatMap(stored -> userRepository.lockAgainstDelete(stored.userId()))
				.orElseThrow(TokenService::invalidRefreshToken);
		// 같은 토큰의 요청이 동시에 와도 지우기에 성공한 하나만 통과한다
		if (!refreshTokenStore.delete(userId, tokenHash)) {
			throw invalidRefreshToken();
		}
		return issue(userId);
	}

	/** 그 사용자의 리프레시 토큰이면 지운다. 아니면 아무 일도 하지 않는다. */
	@Transactional
	public void revoke(Long userId, String refreshToken) {
		refreshTokenStore.delete(userId, hash(refreshToken));
	}

	// 만료 시각이 되는 순간부터 만료다
	private boolean isAlive(StoredRefreshToken stored) {
		return OffsetDateTime.now(clock).isBefore(stored.expiresAt());
	}

	private static BusinessException invalidRefreshToken() {
		return new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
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
