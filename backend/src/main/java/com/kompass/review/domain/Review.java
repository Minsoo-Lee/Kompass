package com.kompass.review.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.kompass.global.entity.SoftDeleteEntity;

/** 계획이 끝난 뒤 피코칭자가 쓰는 복기. 계획마다 하나이고 낸 뒤에는 고칠 수 없다. */
@Entity
@Table(name = "reviews")
public class Review extends SoftDeleteEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "plan_id", nullable = false)
	private Long planId;

	@Column(nullable = false, length = 2000)
	private String content;

	protected Review() {
	}

	public Review(Long planId, String content) {
		this.planId = planId;
		this.content = content;
	}

	public Long getId() {
		return id;
	}

	public Long getPlanId() {
		return planId;
	}

	public String getContent() {
		return content;
	}

}
