package com.kompass.global.entity;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;

/** 행을 남기고 지운 시각만 적는 엔티티의 공통 부모. */
// 평소 삭제는 행을 지우지 않고 deleted_at만 채운다
@MappedSuperclass
public abstract class SoftDeleteEntity extends TimeBaseEntity {

	@Column(name = "deleted_at")
	private OffsetDateTime deletedAt;

	/** 지운 시각은 부르는 쪽이 Clock 빈에서 구해 넘긴다. 만든 시각, 고친 시각처럼 마이크로초에서 자른다. */
	public void softDelete(OffsetDateTime now) {
		this.deletedAt = now.truncatedTo(ChronoUnit.MICROS);
	}

	public OffsetDateTime getDeletedAt() {
		return deletedAt;
	}

}
