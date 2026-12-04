package com.kompass.global.config;

import java.util.Arrays;
import java.util.stream.Stream;

import org.flywaydb.core.api.Location;
import org.springframework.boot.flyway.autoconfigure.FlywayConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** 테스트 계정을 넣는 마이그레이션 위치를 더한다. */
// application-local.yaml에 적으면 local과 prod를 함께 켰을 때도 읽히므로 여기서 정한다
@Configuration(proxyBeanMethods = false)
@Profile("local & !prod")
class DevAccountMigrationConfig {

	@Bean
	FlywayConfigurationCustomizer devAccountLocation() {
		return configuration -> configuration.locations(Stream.concat(
				Arrays.stream(configuration.getLocations()).map(Location::toString),
				Stream.of("classpath:db/local")).toArray(String[]::new));
	}

}
