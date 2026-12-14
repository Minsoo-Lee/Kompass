package com.kompass.plan.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.kompass.plan.domain.PlanRejection;

/** 계획의 반려 이력을 DB에서 찾고 넣는다. */
public interface PlanRejectionRepository extends JpaRepository<PlanRejection, Long> {

	List<PlanRejection> findByPlanIdAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(Long planId);

}
