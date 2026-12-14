package com.kompass.plan.repository;

import java.util.Collection;
import java.util.List;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.kompass.plan.domain.PlanRejection;

/** 계획의 반려 이력을 DB에서 찾고 넣는다. */
public interface PlanRejectionRepository extends JpaRepository<PlanRejection, Long> {

	List<PlanRejection> findByPlanIdAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(Long planId);

	/** 주어진 계획 중 지우지 않은 반려 이력이 있는 계획의 ID. */
	@Query("SELECT DISTINCT r.planId FROM PlanRejection r WHERE r.planId IN :planIds AND r.deletedAt IS NULL")
	Set<Long> findRejectedPlanIds(@Param("planIds") Collection<Long> planIds);

}
