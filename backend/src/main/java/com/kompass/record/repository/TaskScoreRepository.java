package com.kompass.record.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.kompass.record.domain.TaskScore;

/** 하루 기록의 할 일 점수를 DB에서 찾고 넣는다. */
public interface TaskScoreRepository extends JpaRepository<TaskScore, Long> {

	List<TaskScore> findByDailyRecordIdAndDeletedAtIsNull(Long dailyRecordId);

	/** 여러 하루 기록의 점수를 한 번에 가져온다. 할 일 순서(position)대로다. */
	@Query("""
			SELECT s FROM TaskScore s JOIN PlanTask t ON t.id = s.planTaskId
			WHERE s.dailyRecordId IN :dailyRecordIds AND s.deletedAt IS NULL ORDER BY t.position""")
	List<TaskScore> findByDailyRecordIdsOrderByPosition(@Param("dailyRecordIds") Collection<Long> dailyRecordIds);

}
