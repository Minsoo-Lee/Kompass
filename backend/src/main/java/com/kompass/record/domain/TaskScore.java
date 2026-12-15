package com.kompass.record.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.kompass.global.entity.SoftDeleteEntity;

/** 하루 기록 안의 할 일 하나의 점수(0~10). */
@Entity
@Table(name = "task_scores")
public class TaskScore extends SoftDeleteEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "daily_record_id", nullable = false)
	private Long dailyRecordId;

	@Column(name = "plan_task_id", nullable = false)
	private Long planTaskId;

	// 컬럼이 SMALLINT다
	@JdbcTypeCode(SqlTypes.SMALLINT)
	@Column(nullable = false)
	private Integer score;

	protected TaskScore() {
	}

	public TaskScore(Long dailyRecordId, Long planTaskId, int score) {
		this.dailyRecordId = dailyRecordId;
		this.planTaskId = planTaskId;
		this.score = score;
	}

	public void changeScore(int score) {
		this.score = score;
	}

	public Long getId() {
		return id;
	}

	public Long getDailyRecordId() {
		return dailyRecordId;
	}

	public Long getPlanTaskId() {
		return planTaskId;
	}

	public int getScore() {
		return score;
	}

}
