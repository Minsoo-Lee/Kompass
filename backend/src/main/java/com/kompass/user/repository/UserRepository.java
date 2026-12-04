package com.kompass.user.repository;

import java.time.OffsetDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.kompass.user.domain.SocialProvider;
import com.kompass.user.domain.User;

/** 사용자를 DB에서 찾고 넣는다. */
public interface UserRepository extends JpaRepository<User, Long> {

	Optional<User> findByIdAndDeletedAtIsNull(Long id);

	Optional<User> findByProviderAndProviderUserIdAndDeletedAtIsNull(SocialProvider provider, String providerUserId);

	/** 같은 소셜 계정이 이미 있으면 넣지 않는다. 동시에 넣어도 오류가 나지 않는다. */
	// 값이 NULL이면 DB가 타입을 알 수 없어 CAST를 붙인다
	@Modifying
	@Query(nativeQuery = true, value = """
			INSERT INTO users (role, status, real_name, provider, provider_user_id, approved_at,
				created_at, updated_at)
			VALUES (:role, :status, CAST(:realName AS varchar), :provider, :providerUserId,
				CAST(:approvedAt AS timestamptz), :now, :now)
			ON CONFLICT (provider, provider_user_id) WHERE deleted_at IS NULL DO NOTHING""")
	void insertIfAbsent(@Param("role") String role, @Param("status") String status,
			@Param("realName") String realName, @Param("provider") String provider,
			@Param("providerUserId") String providerUserId, @Param("approvedAt") OffsetDateTime approvedAt,
			@Param("now") OffsetDateTime now);

}
