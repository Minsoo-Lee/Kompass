package com.kompass.global.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.ZoneId;
import java.util.TimeZone;
import java.util.concurrent.atomic.AtomicReference;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ApplicationContext;

import com.kompass.KompassApplication;
import com.kompass.support.IntegrationTest;

/** 서버와 DB 연결이 한국 시간을 쓰는지 시험한다. */
@IntegrationTest
class TimeZoneTest {

	private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

	@Autowired
	private ApplicationContext context;

	@Autowired
	private HikariDataSource dataSource;

	private TimeZone original;

	@BeforeEach
	void 원래_시간대를_기억한다() {
		original = TimeZone.getDefault();
	}

	@AfterEach
	void 시간대를_되돌린다() {
		TimeZone.setDefault(original);
	}

	@Test
	void Clock_빈은_하나이고_한국_시간이다() {
		assertThat(context.getBeansOfType(Clock.class)).hasSize(1);
		assertThat(context.getBean(Clock.class).getZone()).isEqualTo(SEOUL);
	}

	@Test
	void 테스트_JVM은_한국_시간이다() {
		assertThat(ZoneId.systemDefault()).isEqualTo(SEOUL);
	}

	@Test
	void main은_애플리케이션을_띄우기_전에_JVM을_한국_시간으로_맞춘다() {
		TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
		AtomicReference<ZoneId> zoneAtRun = new AtomicReference<>();

		try (MockedStatic<SpringApplication> application = mockStatic(SpringApplication.class)) {
			application.when(() -> SpringApplication.run(any(Class.class), any(String[].class)))
					.thenAnswer(invocation -> {
						zoneAtRun.set(ZoneId.systemDefault());
						return null;
					});
			KompassApplication.main(new String[0]);
		}

		assertThat(zoneAtRun.get()).isEqualTo(SEOUL);
	}

	@Test
	void JVM이_한국_시간이_아니어도_DB_세션은_한국_시간이다() throws SQLException {
		// PostgreSQL 드라이버는 JVM 시간대를 세션에 넘긴다. UTC로 바꿔 우연히 맞는 경우를 없앤다
		TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
		HikariConfig config = new HikariConfig();
		dataSource.copyStateTo(config);

		try (Connection plain = DriverManager.getConnection(
				config.getJdbcUrl(), config.getUsername(), config.getPassword())) {
			assertThat(sessionTimeZone(plain)).isEqualTo("UTC");
		}
		try (HikariDataSource fresh = new HikariDataSource(config); Connection connection = fresh.getConnection()) {
			assertThat(sessionTimeZone(connection)).isEqualTo("Asia/Seoul");
		}
	}

	private String sessionTimeZone(Connection connection) throws SQLException {
		try (Statement statement = connection.createStatement();
				ResultSet result = statement.executeQuery("SHOW TIME ZONE")) {
			result.next();
			return result.getString(1);
		}
	}

}
