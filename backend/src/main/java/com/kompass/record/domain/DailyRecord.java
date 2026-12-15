package com.kompass.record.domain;

import java.time.LocalDate;
import java.time.OffsetDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.kompass.global.entity.SoftDeleteEntity;

/** 계획 하나의 하루 기록: 하루 한마디. 할 일 점수는 task_scores에 따로 있다. */
@Entity
@Table(name = "daily_records")
public class DailyRecord extends SoftDeleteEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "plan_id", nullable = false)
	private Long planId;

	@Column(name = "record_date", nullable = false)
	private LocalDate recordDate;

	@Column(nullable = false, length = 300)
	private String comment;

	protected DailyRecord() {
	}

	public DailyRecord(Long planId, LocalDate recordDate, String comment) {
		this.planId = planId;
		this.recordDate = recordDate;
		this.comment = comment;
	}

	/** 같은 날짜로 다시 저장한다. 내용이 같아도 고친 시각은 새로 찍는다. */
	public void overwrite(String comment, OffsetDateTime now) {
		this.comment = comment;
		touch(now);
	}

	public Long getId() {
		return id;
	}

	public Long getPlanId() {
		return planId;
	}

	public LocalDate getRecordDate() {
		return recordDate;
	}

	public String getComment() {
		return comment;
	}

}
