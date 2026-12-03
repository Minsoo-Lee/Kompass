package com.kompass.global.entity;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/** 만든 시각과 고친 시각이 Clock 빈의 시각으로 채워지게 한다. */
@Configuration(proxyBeanMethods = false)
@EnableJpaAuditing(dateTimeProviderRef = "clockDateTimeProvider")
class JpaAuditingConfig {

	// PostgreSQL은 마이크로초까지 저장하며 반올림한다. 저장 전과 후의 값이 달라지지 않게 미리 자른다
	@Bean
	DateTimeProvider clockDateTimeProvider(Clock clock) {
		return () -> Optional.of(OffsetDateTime.now(clock).truncatedTo(ChronoUnit.MICROS));
	}

}
