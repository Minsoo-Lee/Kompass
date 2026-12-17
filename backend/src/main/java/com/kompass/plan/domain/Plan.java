package com.kompass.plan.domain;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.kompass.global.entity.SoftDeleteEntity;

/** 피코칭자의 계획: 목표 한 문장, 기간, 상태. 할 일과 반려 이력은 따로 있다. */
@Entity
@Table(name = "plans")
public class Plan extends SoftDeleteEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "user_id", nullable = false)
	private Long userId;

	@Column(nullable = false, length = 100)
	private String goal;

	// 컬럼이 SMALLINT다
	@JdbcTypeCode(SqlTypes.SMALLINT)
	@Column(name = "duration_weeks", nullable = false)
	private Integer durationWeeks;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private PlanStatus status;

	@Column(name = "approved_at")
	private OffsetDateTime approvedAt;

	@Column(name = "start_date")
	private LocalDate startDate;

	@Column(name = "end_date")
	private LocalDate endDate;

	@Column(name = "stopped_at")
	private OffsetDateTime stoppedAt;

	// 마지막으로 제출한 시각. 재제출(3-4)할 때도 새로 채운다
	@Column(name = "submitted_at", nullable = false)
	private OffsetDateTime submittedAt;

	protected Plan() {
	}

	/** 새로 제출한 계획. 승인 대기로 시작한다. */
	public Plan(Long userId, String goal, int durationWeeks, OffsetDateTime submittedAt) {
		this.userId = userId;
		this.submittedAt = submittedAt;
		this.goal = goal;
		this.durationWeeks = durationWeeks;
		this.status = PlanStatus.PENDING;
	}

	/** 승인한다. 승인한 날(now의 날짜, 한국) 다음 날 시작해 주 수 × 7일 동안이다. */
	public void approve(OffsetDateTime now) {
		this.status = PlanStatus.APPROVED;
		this.approvedAt = now;
		this.startDate = now.toLocalDate().plusDays(1);
		this.endDate = startDate.plusDays(7L * durationWeeks - 1);
	}

	/** 반려한다. 사유는 plan_rejections에 따로 남긴다. */
	public void reject() {
		this.status = PlanStatus.REJECTED;
	}

	/** 반려된 계획을 고쳐 다시 낸다. 승인 대기로 돌아가고 제출 시각을 새로 채운다. 할 일은 서비스가 바꾼다. */
	public void resubmit(String goal, int durationWeeks, OffsetDateTime submittedAt) {
		this.goal = goal;
		this.durationWeeks = durationWeeks;
		this.submittedAt = submittedAt;
		this.status = PlanStatus.PENDING;
	}

	/** 중단한다. 그때까지의 기록은 지우지 않는다. */
	public void stop(OffsetDateTime now) {
		this.status = PlanStatus.STOPPED;
		this.stoppedAt = now;
	}

	/** 복기를 냈다. 코치의 응원을 기다린다. */
	public void review() {
		this.status = PlanStatus.REVIEWED;
	}

	/** 코치가 응원글을 남겼다. 계획이 완료된다. */
	public void complete() {
		this.status = PlanStatus.COMPLETED;
	}

	public PlanPhase phase(LocalDate today) {
		return PlanPhase.of(status, startDate, endDate, today);
	}

	/** 진행 중일 때만 몇째 날인지 준다. 시작일이 1일째다. 다른 단계에서는 null이다. */
	public Integer dayNumber(LocalDate today) {
		return phase(today) == PlanPhase.IN_PROGRESS ? (int) ChronoUnit.DAYS.between(startDate, today) + 1 : null;
	}

	public Long getId() {
		return id;
	}

	public Long getUserId() {
		return userId;
	}

	public String getGoal() {
		return goal;
	}

	public OffsetDateTime getSubmittedAt() {
		return submittedAt;
	}

	public int getDurationWeeks() {
		return durationWeeks;
	}

	public PlanStatus getStatus() {
		return status;
	}

	public OffsetDateTime getApprovedAt() {
		return approvedAt;
	}

	public LocalDate getStartDate() {
		return startDate;
	}

	public LocalDate getEndDate() {
		return endDate;
	}

	public OffsetDateTime getStoppedAt() {
		return stoppedAt;
	}

}
