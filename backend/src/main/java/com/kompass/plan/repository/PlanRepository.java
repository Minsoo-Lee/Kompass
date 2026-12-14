package com.kompass.plan.repository;

import java.util.Collection;

import org.springframework.data.jpa.repository.JpaRepository;

import com.kompass.plan.domain.Plan;
import com.kompass.plan.domain.PlanStatus;

/** 계획을 DB에서 찾고 넣는다. */
public interface PlanRepository extends JpaRepository<Plan, Long> {

	boolean existsByUserIdAndStatusInAndDeletedAtIsNull(Long userId, Collection<PlanStatus> statuses);

}
