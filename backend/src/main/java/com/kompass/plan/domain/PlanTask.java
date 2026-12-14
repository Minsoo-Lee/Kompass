package com.kompass.plan.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.kompass.global.entity.SoftDeleteEntity;

/** 계획의 매일 할 일 하나. */
@Entity
@Table(name = "plan_tasks")
public class PlanTask extends SoftDeleteEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "plan_id", nullable = false)
	private Long planId;

	// 컬럼이 SMALLINT다
	@JdbcTypeCode(SqlTypes.SMALLINT)
	@Column(nullable = false)
	private Integer position;

	@Column(nullable = false, length = 30)
	private String title;

	protected PlanTask() {
	}

	public PlanTask(Long planId, int position, String title) {
		this.planId = planId;
		this.position = position;
		this.title = title;
	}

	public Long getId() {
		return id;
	}

	public Long getPlanId() {
		return planId;
	}

	public int getPosition() {
		return position;
	}

	public String getTitle() {
		return title;
	}

}
