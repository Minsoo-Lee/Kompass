package com.kompass.auth.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.kompass.auth.domain.RefreshToken;

/** refresh_tokens 테이블을 읽고 쓴다. JpaRefreshTokenStore만 쓴다. */
interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

	@Query("""
			SELECT new com.kompass.auth.repository.StoredRefreshToken(t.userId, t.expiresAt)
			FROM RefreshToken t WHERE t.tokenHash = :tokenHash""")
	Optional<StoredRefreshToken> findStored(@Param("tokenHash") String tokenHash);

	/** 지운 행의 수를 돌려준다. */
	@Modifying
	@Query("DELETE FROM RefreshToken t WHERE t.userId = :userId AND t.tokenHash = :tokenHash")
	int deleteOne(@Param("userId") Long userId, @Param("tokenHash") String tokenHash);

}
