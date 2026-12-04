package com.kompass.auth.repository;

import java.time.OffsetDateTime;
import java.util.Optional;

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

	@Override
	public Optional<StoredRefreshToken> find(String tokenHash) {
		return repository.findStored(tokenHash);
	}

	@Override
	public boolean delete(Long userId, String tokenHash) {
		return repository.deleteOne(userId, tokenHash) == 1;
	}

}
