package com.kompass.plan.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.kompass.plan.domain.Plan;
import com.kompass.plan.domain.PlanStatus;

/** 계획을 DB에서 찾고 넣는다. */
public interface PlanRepository extends JpaRepository<Plan, Long> {

	boolean existsByUserIdAndStatusInAndDeletedAtIsNull(Long userId, Collection<PlanStatus> statuses);

	Optional<Plan> findFirstByUserIdAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(Long userId);

	Optional<Plan> findFirstByUserIdAndStatusInAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(Long userId,
			Collection<PlanStatus> statuses);

	/** 사용자마다 지우지 않은 계획 중 가장 최근 것 하나. 계획이 없는 사용자는 결과에 없다. */
	@Query(nativeQuery = true, value = """
			SELECT DISTINCT ON (user_id) * FROM plans
			WHERE user_id IN (:userIds) AND deleted_at IS NULL
			ORDER BY user_id, created_at DESC, id DESC""")
	List<Plan> findLatestByUserIds(@Param("userIds") Collection<Long> userIds);

	/** 계획마다 복기를 쓴 시각. 복기가 없는 계획은 결과에 없다. */
	// TODO(5단계): Review 엔티티가 생기면 그 저장소로 옮긴다
	@Query(nativeQuery = true, value = """
			SELECT plan_id AS planId, created_at AS reviewedAt FROM reviews
			WHERE plan_id IN (:planIds) AND deleted_at IS NULL""")
	List<ReviewedAt> findReviewedAt(@Param("planIds") Collection<Long> planIds);

	interface ReviewedAt {

		Long getPlanId();

		// 네이티브 쿼리의 timestamptz는 Instant로 온다
		Instant getReviewedAt();

	}

	List<Plan> findByUserIdAndStatusInAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(Long userId,
			Collection<PlanStatus> statuses);

	Optional<Plan> findByIdAndDeletedAtIsNull(Long id);

	List<Plan> findByStatusAndDeletedAtIsNullOrderBySubmittedAtAscIdAsc(PlanStatus status);

	/** 이 트랜잭션이 끝날 때까지 이 계획의 상태 바꾸기(승인, 반려, 재제출 등)를 한 줄로 세운다. 없거나 지웠으면 비어 있다. */
	// NO KEY UPDATE라 할 일과 기록 행의 외래 키 확인(KEY SHARE)은 기다리게 하지 않는다
	@Query(nativeQuery = true, value = """
			SELECT * FROM plans WHERE id = :id AND deleted_at IS NULL FOR NO KEY UPDATE""")
	Optional<Plan> lockById(@Param("id") Long id);

}
