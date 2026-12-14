package com.kompass.plan.repository;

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
