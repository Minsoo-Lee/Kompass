package com.kompass.global.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import com.kompass.support.IntegrationTest;

import kompasstest.EntitySample;

/** 만든 시각, 고친 시각, 지운 시각이 맞게 저장되는지 시험한다. */
@IntegrationTest
@TestPropertySource(properties = "spring.flyway.locations=classpath:db/migration,classpath:db/testmigration")
class EntityTest {

	private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

	private static final String CREATED = "2026-11-25T21:30:00.123456+09:00";

	private static final String LATER = "2026-11-26T00:00:01+09:00";

	@MockitoBean
	private Clock clock;

	@Autowired
	private EntityManager entityManager;

	@Autowired
	private TransactionTemplate transaction;

	@BeforeEach
	void 시계를_고정한다() {
		Mockito.when(clock.getZone()).thenReturn(SEOUL);
		// 나노초까지 있는 시각. 저장할 때 마이크로초에서 잘린다
		setNow("2026-11-25T21:30:00.123456789+09:00");
	}

	@Test
	void 만들면_두_시각이_Clock의_시각이고_DB와_메모리가_같다() {
		EntitySample sample = save();

		assertThat(sample.getCreatedAt()).isEqualTo(CREATED);
		assertThat(sample.getUpdatedAt()).isEqualTo(CREATED);
		assertThat(sample.getDeletedAt()).isNull();
		EntitySample found = find(sample.getId());
		assertThat(found.getCreatedAt()).isEqualTo(CREATED);
		assertThat(found.getUpdatedAt()).isEqualTo(CREATED);
	}

	@Test
	void 고치면_updated_at만_바뀐다() {
		Long id = save().getId();
		setNow(LATER);

		transaction.executeWithoutResult(status -> entityManager.find(EntitySample.class, id).rename("new"));

		EntitySample found = find(id);
		assertThat(found.getCreatedAt()).isEqualTo(CREATED);
		assertThat(found.getUpdatedAt()).isEqualTo(LATER);
	}

	@Test
	void touch하면_바뀐_칸이_없어도_updated_at이_바뀐다() {
		Long id = save().getId();
		setNow(LATER);

		transaction.executeWithoutResult(status -> {
			EntitySample sample = entityManager.find(EntitySample.class, id);
			sample.rename("old");
			sample.touch(OffsetDateTime.now(clock));
		});

		EntitySample found = find(id);
		assertThat(found.getCreatedAt()).isEqualTo(CREATED);
		assertThat(found.getUpdatedAt()).isEqualTo(LATER);
	}

	@Test
	void 소프트_삭제는_행을_남기고_deleted_at을_채운다() {
		Long id = save().getId();
		// 반올림하면 .000001이 되는 시각
		setNow("2026-11-26T00:00:01.000000999+09:00");

		EntitySample deleted = transaction.execute(status -> {
			EntitySample sample = entityManager.find(EntitySample.class, id);
			sample.softDelete(OffsetDateTime.now(clock));
			return sample;
		});

		assertThat(deleted.getDeletedAt()).isEqualTo(LATER);
		assertThat(deleted.getUpdatedAt()).isEqualTo(LATER);

		EntitySample found = find(id);
		assertThat(found.getDeletedAt()).isEqualTo(LATER);
		assertThat(found.getCreatedAt()).isEqualTo(CREATED);
	}

	private void setNow(String time) {
		Instant now = OffsetDateTime.parse(time).toInstant();
		Mockito.when(clock.instant()).thenReturn(now);
	}

	private EntitySample save() {
		return transaction.execute(status -> {
			EntitySample sample = new EntitySample("old");
			entityManager.persist(sample);
			return sample;
		});
	}

	private EntitySample find(Long id) {
		return transaction.execute(status -> entityManager.find(EntitySample.class, id));
	}

	/** 이 테스트에서만 시험용 엔티티도 함께 읽게 한다. */
	@TestConfiguration
	@EntityScan({ "com.kompass", "kompasstest" })
	static class Config {
	}

}
