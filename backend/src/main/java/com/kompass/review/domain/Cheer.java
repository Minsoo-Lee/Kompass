package com.kompass.review.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.kompass.global.entity.SoftDeleteEntity;

/** 복기에 코치가 남기는 응원글. 복기마다 하나이고 낸 뒤에는 고칠 수 없다. */
@Entity
@Table(name = "cheers")
public class Cheer extends SoftDeleteEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "review_id", nullable = false)
	private Long reviewId;

	@Column(nullable = false, length = 2000)
	private String content;

	protected Cheer() {
	}

	public Cheer(Long reviewId, String content) {
		this.reviewId = reviewId;
		this.content = content;
	}

	public Long getId() {
		return id;
	}

	public Long getReviewId() {
		return reviewId;
	}

	public String getContent() {
		return content;
	}

}
