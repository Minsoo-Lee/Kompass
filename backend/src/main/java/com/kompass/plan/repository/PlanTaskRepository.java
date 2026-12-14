package com.kompass.plan.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.kompass.plan.domain.PlanTask;

/** 계획의 할 일을 DB에서 찾고 넣는다. */
public interface PlanTaskRepository extends JpaRepository<PlanTask, Long> {

	List<PlanTask> findByPlanIdAndDeletedAtIsNullOrderByPositionAsc(Long planId);

	List<PlanTask> findByPlanIdInAndDeletedAtIsNullOrderByPositionAsc(Collection<Long> planIds);

}
