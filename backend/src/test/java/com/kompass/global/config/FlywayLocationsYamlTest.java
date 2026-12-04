package com.kompass.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;

/** 설정 파일이 마이그레이션 위치를 정하지 않는지 시험한다. */
// yaml에 적으면 local과 prod를 함께 켰을 때도 테스트 계정이 들어갈 수 있다.
// 파일만 읽으므로 .env는 읽지 않는다
class FlywayLocationsYamlTest {

	@ParameterizedTest
	@ValueSource(strings = { "application.yaml", "application-local.yaml", "application-prod.yaml" })
	void 설정_파일에_마이그레이션_위치가_없다(String file) throws IOException {
		assertThat(setsLocations(new ClassPathResource(file))).isFalse();
	}

	// 위의 검사가 헛돌지 않는지 본다
	@ParameterizedTest
	@ValueSource(strings = {
			"spring:\n  flyway:\n    locations: classpath:db/local",
			"spring:\n  flyway:\n    locations:\n      - classpath:db/migration\n      - classpath:db/local",
			"spring.flyway.locations: classpath:db/local",
			"spring.flyway:\n  locations: classpath:db/local",
			"spring:\n  flyway.locations: classpath:db/local",
			"spring.flyway.locations[0]: classpath:db/local",
			"a: 1\n---\nb: 2\n---\nspring:\n  flyway:\n    locations: classpath:db/local"
	})
	void 어떤_모양으로_적어도_찾는다(String yaml) throws IOException {
		assertThat(setsLocations(resource(yaml))).isTrue();
	}

	@Test
	void 다른_flyway_설정은_상관없다() throws IOException {
		assertThat(setsLocations(resource("spring:\n  flyway:\n    enabled: true"))).isFalse();
	}

	private static Resource resource(String yaml) {
		return new ByteArrayResource(yaml.getBytes(StandardCharsets.UTF_8));
	}

	private static boolean setsLocations(Resource resource) throws IOException {
		List<PropertySource<?>> documents = new YamlPropertySourceLoader().load("yaml", resource);
		assertThat(documents).isNotEmpty();
		// 문서를 하나씩 본다
		return documents.stream().anyMatch(document -> new Binder(ConfigurationPropertySources.from(document))
				.bind("spring.flyway.locations", Bindable.listOf(String.class))
				.isBound());
	}

}
