package com.kompass.user.repository;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.kompass.user.domain.SocialProvider;
import com.kompass.user.domain.User;
import com.kompass.user.domain.UserRole;
import com.kompass.user.domain.UserStatus;

/** 사용자를 DB에서 찾고 넣는다. */
public interface UserRepository extends JpaRepository<User, Long> {

	Optional<User> findByIdAndDeletedAtIsNull(Long id);

	Optional<User> findByProviderAndProviderUserIdAndDeletedAtIsNull(SocialProvider provider, String providerUserId);

	List<User> findByStatusAndDeletedAtIsNullOrderByNameCreatedAtAscIdAsc(UserStatus status);

	List<User> findByRoleAndStatusInAndDeletedAtIsNull(UserRole role, Collection<UserStatus> statuses);

	Optional<User> findByIdAndRoleAndStatusInAndDeletedAtIsNull(Long id, UserRole role, Collection<UserStatus> statuses);

	/** 이 트랜잭션이 끝날 때까지 사용자 행이 지워지지 않게 잡는다. 이미 지운 사용자면 비어 있다. */
	// KEY SHARE는 행 삭제만 막는다. 실명 입력이나 가입 승인은 기다리게 하지 않는다
	@Query(nativeQuery = true, value = """
			SELECT id FROM users WHERE id = :id AND deleted_at IS NULL FOR KEY SHARE""")
	Optional<Long> lockAgainstDelete(@Param("id") Long id);

	/** 이 트랜잭션이 끝날 때까지 같은 사용자의 계획 쓰기를 한 줄로 세운다. 이미 지운 사용자면 비어 있다. */
	// NO KEY UPDATE끼리는 서로 기다린다. KEY SHARE(토큰 처리)는 기다리게 하지 않는다
	@Query(nativeQuery = true, value = """
			SELECT id FROM users WHERE id = :id AND deleted_at IS NULL FOR NO KEY UPDATE""")
	Optional<Long> lockForPlanWrite(@Param("id") Long id);

	/** 실명 입력 전일 때만 실명과 제출 시각을 넣고 가입 승인 대기로 바꾼다. 바꾼 행 수(0 또는 1)를 돌려준다. */
	// 일괄 UPDATE는 자동으로 updated_at을 채우지 않아 직접 넣는다
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("""
			UPDATE User u SET u.realName = :realName, u.status = com.kompass.user.domain.UserStatus.PENDING,
				u.nameCreatedAt = :now, u.updatedAt = :now
			WHERE u.id = :id AND u.deletedAt IS NULL AND u.status = com.kompass.user.domain.UserStatus.NAME_REQUIRED""")
	int setNameIfRequired(@Param("id") Long id, @Param("realName") String realName,
			@Param("now") OffsetDateTime now);

	/** 같은 소셜 계정이 이미 있으면 넣지 않는다. 동시에 넣어도 오류가 나지 않는다. */
	// 값이 NULL이면 DB가 타입을 알 수 없어 CAST를 붙인다. 실명 입력 전이 아닌 상태로 만들면 실명 제출 시각도 지금이다
	@Modifying
	@Query(nativeQuery = true, value = """
			INSERT INTO users (role, status, real_name, provider, provider_user_id, approved_at,
				name_created_at, created_at, updated_at)
			VALUES (:role, :status, CAST(:realName AS varchar), :provider, :providerUserId,
				CAST(:approvedAt AS timestamptz),
				CASE WHEN :status = 'NAME_REQUIRED' THEN NULL ELSE CAST(:now AS timestamptz) END, :now, :now)
			ON CONFLICT (provider, provider_user_id) WHERE deleted_at IS NULL DO NOTHING""")
	void insertIfAbsent(@Param("role") String role, @Param("status") String status,
			@Param("realName") String realName, @Param("provider") String provider,
			@Param("providerUserId") String providerUserId, @Param("approvedAt") OffsetDateTime approvedAt,
			@Param("now") OffsetDateTime now);

	/** 가입 승인 대기일 때만 활성으로 바꾸고 승인 시각을 넣는다. 바꾼 행 수(0 또는 1)를 돌려준다. */
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("""
			UPDATE User u SET u.status = com.kompass.user.domain.UserStatus.ACTIVE, u.approvedAt = :now,
				u.updatedAt = :now
			WHERE u.id = :id AND u.deletedAt IS NULL AND u.status = com.kompass.user.domain.UserStatus.PENDING""")
	int approveIfPending(@Param("id") Long id, @Param("now") OffsetDateTime now);

	/** 가입 승인 대기일 때만 행을 실제로 지운다. 딸린 행은 DB의 CASCADE로 지워진다. 지운 행 수(0 또는 1)를 돌려준다. */
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("""
			DELETE FROM User u
			WHERE u.id = :id AND u.deletedAt IS NULL AND u.status = com.kompass.user.domain.UserStatus.PENDING""")
	int deleteIfPending(@Param("id") Long id);

	/** 승인된 피코칭자일 때만 행을 실제로 지운다. 딸린 행은 DB의 CASCADE로 지워진다. 지운 행 수(0 또는 1)를 돌려준다. */
	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("""
			DELETE FROM User u
			WHERE u.id = :id AND u.deletedAt IS NULL AND u.role = com.kompass.user.domain.UserRole.COACHEE
				AND u.status = com.kompass.user.domain.UserStatus.ACTIVE""")
	int deleteIfActiveCoachee(@Param("id") Long id);

}
