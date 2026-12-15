package com.kompass.global.entity;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/** 만든 시각과 고친 시각을 가진 모든 엔티티의 공통 부모. */
// 값은 Clock 빈에서 나온다 (JpaAuditingConfig)
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class TimeBaseEntity {

	@CreatedDate
	@Column(name = "created_at", nullable = false, updatable = false)
	private OffsetDateTime createdAt;

	@LastModifiedDate
	@Column(name = "updated_at", nullable = false)
	private OffsetDateTime updatedAt;

	/**
	 * 바뀐 칸이 없어도 고친 시각을 새로 찍는다. 같은 내용으로 다시 저장할 때 부른다.
	 * 시각은 부르는 쪽이 Clock 빈에서 구해 넘긴다.
	 */
	// @LastModifiedDate는 Hibernate가 바뀐 칸을 찾아 UPDATE할 때만 채워진다. 여기서 값을 바꿔 UPDATE가 나가게 한다
	public void touch(OffsetDateTime now) {
		this.updatedAt = now.truncatedTo(ChronoUnit.MICROS);
	}

	public OffsetDateTime getCreatedAt() {
		return createdAt;
	}

	public OffsetDateTime getUpdatedAt() {
		return updatedAt;
	}

}
