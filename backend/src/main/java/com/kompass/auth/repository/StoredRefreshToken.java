package com.kompass.auth.repository;

import java.time.OffsetDateTime;

/** 저장된 리프레시 토큰의 주인과 만료 시각. */
public record StoredRefreshToken(Long userId, OffsetDateTime expiresAt) {
}
