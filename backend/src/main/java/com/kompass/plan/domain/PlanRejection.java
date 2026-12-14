package com.kompass.plan.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.kompass.global.entity.SoftDeleteEntity;

/** 코치가 계획을 반려한 이유 하나. 이전 이유도 남긴다. */
@Entity
@Table(name = "plan_rejections")
public class PlanRejection extends SoftDeleteEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "plan_id", nullable = false)
	private Long planId;

	@Column(nullable = false, length = 300)
	private String reason;

	protected PlanRejection() {
	}

	public PlanRejection(Long planId, String reason) {
		this.planId = planId;
		this.reason = reason;
	}

	public Long getId() {
		return id;
	}

	public Long getPlanId() {
		return planId;
	}

	public String getReason() {
		return reason;
	}

}
