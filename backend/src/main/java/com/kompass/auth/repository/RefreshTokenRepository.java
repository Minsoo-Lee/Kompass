package com.kompass.auth.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.kompass.auth.domain.RefreshToken;

/** refresh_tokens 테이블을 읽고 쓴다. JpaRefreshTokenStore만 쓴다. */
interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
}
