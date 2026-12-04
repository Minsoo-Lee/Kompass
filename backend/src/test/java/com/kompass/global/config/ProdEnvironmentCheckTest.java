package com.kompass.global.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.FieldSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.mock.env.MockEnvironment;

/** 운영 환경 변수가 빠지면 시작을 멈추는지 시험한다. */
// 컴포넌트 스캔으로 띄워서 @Component와 @Profile까지 시험한다. MockEnvironment라 실제 환경 변수는 보지 않는다
class ProdEnvironmentCheckTest {

	static final List<String> NAMES = List.of(
			"POSTGRES_HOST", "POSTGRES_PORT", "POSTGRES_DB", "POSTGRES_USER", "POSTGRES_PASSWORD",
			"JWT_SECRET");

	@Test
	void prod에서_모두_있으면_뜬다() {
		assertThatCode(() -> start(prodWithout(null))).doesNotThrowAnyException();
	}

	@ParameterizedTest
	@FieldSource("NAMES")
	void prod에서_하나라도_빠지면_그_이름만_알려_주고_멈춘다(String missing) {
		assertThatThrownBy(() -> start(prodWithout(missing)))
				.isInstanceOf(IllegalStateException.class)
				.hasMessage("환경 변수가 없습니다: " + missing);
	}

	@ParameterizedTest
	@ValueSource(strings = { "", " ", " \t " })
	void 비었거나_공백만_있는_값도_없는_것으로_본다(String blank) {
		MockEnvironment environment = prodWithout(null);
		environment.setProperty("POSTGRES_PASSWORD", blank);

		assertThatThrownBy(() -> start(environment))
				.isInstanceOf(IllegalStateException.class)
				.hasMessage("환경 변수가 없습니다: POSTGRES_PASSWORD");
	}

	@Test
	void 여러_개가_빠지면_모두_알려_준다() {
		MockEnvironment environment = new MockEnvironment();
		environment.setActiveProfiles("prod");

		assertThatThrownBy(() -> start(environment))
				.isInstanceOf(IllegalStateException.class)
				.hasMessage("환경 변수가 없습니다: " + String.join(", ", NAMES));
	}

	@ParameterizedTest
	@ValueSource(strings = { "local", "test" })
	void prod가_아니면_검사하지_않는다(String profile) {
		MockEnvironment environment = new MockEnvironment();
		environment.setActiveProfiles(profile);

		assertThatCode(() -> start(environment)).doesNotThrowAnyException();
	}

	private MockEnvironment prodWithout(String missing) {
		MockEnvironment environment = new MockEnvironment();
		environment.setActiveProfiles("prod");
		NAMES.stream().filter(name -> !name.equals(missing)).forEach(name -> environment.setProperty(name, "value"));
		return environment;
	}

	private void start(MockEnvironment environment) {
		try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
			context.setEnvironment(environment);
			context.scan("com.kompass.global.config");
			context.refresh();
		}
	}

}
