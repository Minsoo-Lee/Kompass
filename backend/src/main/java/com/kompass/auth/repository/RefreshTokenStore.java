package com.kompass.auth.repository;

import java.time.OffsetDateTime;
import java.util.Optional;

/** 리프레시 토큰을 저장하는 곳. 나중에 저장소를 바꿀 수 있게 나눠 둔다. */
public interface RefreshTokenStore {

	void save(Long userId, String tokenHash, OffsetDateTime expiresAt);

	Optional<StoredRefreshToken> find(String tokenHash);

	/** 그 사용자의 토큰일 때만 지운다. 동시에 여러 번 불러도 한 번만 true다. */
	boolean delete(Long userId, String tokenHash);

}
