package com.kompass.record.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.kompass.record.domain.TaskScore;

/** 하루 기록의 할 일 점수를 DB에서 찾고 넣는다. */
public interface TaskScoreRepository extends JpaRepository<TaskScore, Long> {

	List<TaskScore> findByDailyRecordIdAndDeletedAtIsNull(Long dailyRecordId);

}
