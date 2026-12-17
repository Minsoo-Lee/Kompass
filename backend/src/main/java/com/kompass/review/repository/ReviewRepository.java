package com.kompass.review.repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.kompass.review.domain.Review;

/** 복기를 DB에서 찾고 넣는다. */
public interface ReviewRepository extends JpaRepository<Review, Long> {

	Optional<Review> findByPlanIdAndDeletedAtIsNull(Long planId);

	/** 계획마다 복기를 쓴 시각. 복기가 없는 계획은 결과에 없다. */
	@Query(nativeQuery = true, value = """
			SELECT plan_id AS planId, created_at AS reviewedAt FROM reviews
			WHERE plan_id IN (:planIds) AND deleted_at IS NULL""")
	List<ReviewedAt> findReviewedAt(@Param("planIds") Collection<Long> planIds);

	interface ReviewedAt {

		Long getPlanId();

		// 네이티브 쿼리의 timestamptz는 Instant로 온다
		Instant getReviewedAt();

	}

}
