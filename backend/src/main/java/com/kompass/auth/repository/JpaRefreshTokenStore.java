package com.kompass.auth.repository;

import java.time.OffsetDateTime;

import org.springframework.stereotype.Component;

import com.kompass.auth.domain.RefreshToken;

/** 리프레시 토큰을 PostgreSQL에 저장한다. */
@Component
class JpaRefreshTokenStore implements RefreshTokenStore {

	private final RefreshTokenRepository repository;

	JpaRefreshTokenStore(RefreshTokenRepository repository) {
		this.repository = repository;
	}

	@Override
	public void save(Long userId, String tokenHash, OffsetDateTime expiresAt) {
		repository.save(new RefreshToken(userId, tokenHash, expiresAt));
	}

}
