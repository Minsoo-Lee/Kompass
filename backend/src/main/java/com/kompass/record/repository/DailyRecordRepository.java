package com.kompass.record.repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.kompass.record.domain.DailyRecord;

/** 하루 기록을 DB에서 찾고 넣는다. */
public interface DailyRecordRepository extends JpaRepository<DailyRecord, Long> {

	Optional<DailyRecord> findByPlanIdAndRecordDateAndDeletedAtIsNull(Long planId, LocalDate recordDate);

	boolean existsByPlanIdAndRecordDateAndDeletedAtIsNull(Long planId, LocalDate recordDate);

	long countByPlanIdAndDeletedAtIsNull(Long planId);

	List<DailyRecord> findByPlanIdAndDeletedAtIsNullOrderByRecordDateAsc(Long planId);

	/** 계획마다 기록한 날 수. 기록이 없는 계획은 결과에 없다. */
	@Query("""
			SELECT r.planId AS planId, COUNT(r) AS days FROM DailyRecord r
			WHERE r.planId IN :planIds AND r.deletedAt IS NULL GROUP BY r.planId""")
	List<RecordedDays> countByPlanIds(@Param("planIds") Collection<Long> planIds);

	interface RecordedDays {

		Long getPlanId();

		long getDays();

	}

}
