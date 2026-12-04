package com.kompass.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.util.ClassUtils;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.kompass.support.IntegrationTest;
import com.kompass.support.LocalIntegrationTest;
import com.kompass.support.RandomJwtSecret;
import com.kompass.support.TestcontainersConfiguration;

/** local이 아니거나 prod를 함께 켜면 테스트 로그인도 테스트 계정도 없는지 시험한다. */
// POSTGRES 값은 시작 확인을 통과하려는 임시 값이다. 실제 접속은 Testcontainers로 한다
class DevLoginAbsentTest {

	// 패키지 밖에서 보이지 않는 클래스가 있어 이름으로 찾는다. 이름이 바뀌면 실패한다
	private static List<Class<?>> devTypes() {
		return Stream.of("com.kompass.auth.controller.DevLoginController",
				"com.kompass.auth.service.DevLoginService",
				"com.kompass.global.config.DevAccountMigrationConfig")
				.<Class<?>>map(name -> ClassUtils.resolveClassName(name, null))
				.toList();
	}

	private static List<RequestMappingInfo> devLoginMappings(ApplicationContext context) {
		return context.getBeansOfType(RequestMappingHandlerMapping.class).values().stream()
				.flatMap(mapping -> mapping.getHandlerMethods().keySet().stream())
				.filter(info -> info.getPatternValues().contains("/api/dev/login"))
				.toList();
	}

	abstract static class Cases {

		@Autowired
		private ApplicationContext context;

		@Autowired
		private JdbcTemplate jdbc;

		abstract String[] profiles();

		@Test
		void 빈도_계정도_없다() {
			assertThat(context.getBean(Environment.class).getActiveProfiles()).containsExactlyInAnyOrder(profiles());
			for (Class<?> type : devTypes()) {
				assertThat(context.getBeanNamesForType(type)).as(type.getName()).isEmpty();
			}
			assertThat(devLoginMappings(context)).isEmpty();
			assertThat(jdbc.queryForObject(
					"SELECT count(*) FROM users WHERE provider_user_id LIKE 'dev-%'", Integer.class)).isZero();
			assertThat(jdbc.queryForList("SELECT script FROM flyway_schema_history", String.class))
					.contains("V1__init.sql")
					.noneMatch(script -> script.startsWith("R__"));
		}

	}

	@Nested
	@SpringBootTest(properties = { "POSTGRES_HOST=unused", "POSTGRES_PORT=1", "POSTGRES_DB=unused",
			"POSTGRES_USER=unused", "POSTGRES_PASSWORD=unused" })
	@ActiveProfiles("prod")
	@Import(TestcontainersConfiguration.class)
	@ContextConfiguration(initializers = RandomJwtSecret.class)
	class Prod extends Cases {

		@Override
		String[] profiles() {
			return new String[] { "prod" };
		}

	}

	// 없는 설정 이름을 주어 실제 .env를 읽지 않게 한다
	@Nested
	@SpringBootTest(properties = { "spring.config.name=no-config-file", "POSTGRES_HOST=unused", "POSTGRES_PORT=1",
			"POSTGRES_DB=unused", "POSTGRES_USER=unused", "POSTGRES_PASSWORD=unused" })
	@ActiveProfiles({ "local", "prod" })
	@Import(TestcontainersConfiguration.class)
	@ContextConfiguration(initializers = RandomJwtSecret.class)
	class LocalAndProd extends Cases {

		@Override
		String[] profiles() {
			return new String[] { "local", "prod" };
		}

	}

	@Nested
	@SpringBootTest
	@Import(TestcontainersConfiguration.class)
	@ContextConfiguration(initializers = RandomJwtSecret.class)
	class NoProfile extends Cases {

		@Override
		String[] profiles() {
			return new String[0];
		}

	}

	@Nested
	@IntegrationTest
	class OtherProfile extends Cases {

		@Override
		String[] profiles() {
			return new String[] { "test" };
		}

	}

	// 위의 "없다" 검사가 헛돌지 않는지 본다
	@Nested
	@LocalIntegrationTest
	class Local {

		@Autowired
		private ApplicationContext context;

		@Test
		void local에는_빈과_주소가_있다() {
			for (Class<?> type : devTypes()) {
				assertThat(context.getBeanNamesForType(type)).as(type.getName()).hasSize(1);
			}
			assertThat(devLoginMappings(context)).hasSize(1);
		}

	}

}
