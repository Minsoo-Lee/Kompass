package com.kompass.auth.repository;

import java.time.OffsetDateTime;

/** 리프레시 토큰을 저장하는 곳. 나중에 저장소를 바꿀 수 있게 나눠 둔다. */
public interface RefreshTokenStore {

	void save(Long userId, String tokenHash, OffsetDateTime expiresAt);

}
