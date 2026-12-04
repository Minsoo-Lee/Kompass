package com.kompass.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.io.PrintWriter;
import java.io.StringWriter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestContextManager;

import com.kompass.support.RandomJwtSecret;
import com.kompass.support.TestcontainersConfiguration;

/** 토큰 서명 키가 없거나 짧으면 서버 전체가 시작하지 못하고, 키 값이 드러나지 않는지 시험한다. */
@ExtendWith(OutputCaptureExtension.class)
class JwtSecretStartupTest {

	private static final String SHORT_SECRET = RandomJwtSecret.generate().substring(0, 31);

	@Test
	void 서명_키가_없으면_시작하지_못한다(CapturedOutput output) {
		Throwable failure = start(WithoutSecret.class);

		assertThat(failure).hasRootCauseInstanceOf(IllegalStateException.class)
				.hasRootCauseMessage("환경 변수가 없습니다: JWT_SECRET");
		assertThat(output).contains("환경 변수가 없습니다: JWT_SECRET");
	}

	@Test
	void 서명_키가_짧으면_시작하지_못하고_값을_드러내지_않는다(CapturedOutput output) {
		Throwable failure = start(WithShortSecret.class);

		assertThat(failure).hasRootCauseInstanceOf(IllegalStateException.class)
				.hasRootCauseMessage("JWT_SECRET이 너무 짧습니다. 32바이트 이상이어야 합니다");
		assertThat(output).contains("JWT_SECRET이 너무 짧습니다");
		// 실패했을 때 키가 리포트에 찍히지 않게 있는지 없는지만 본다
		assertThat(output.getAll().contains(SHORT_SECRET)).as("로그에 키가 있다").isFalse();
		assertThat(stackTrace(failure).contains(SHORT_SECRET)).as("오류에 키가 있다").isFalse();
	}

	private Throwable start(Class<?> server) {
		return catchThrowable(() -> new TestContextManager(server).getTestContext().getApplicationContext());
	}

	private String stackTrace(Throwable failure) {
		StringWriter writer = new StringWriter();
		failure.printStackTrace(new PrintWriter(writer));
		return writer.toString();
	}

	/** 서명 키 없이 띄우는 서버. */
	@SpringBootTest
	@ActiveProfiles("test")
	@Import(TestcontainersConfiguration.class)
	@ContextConfiguration(initializers = NoSecret.class)
	static class WithoutSecret {
	}

	/** 짧은 서명 키로 띄우는 서버. */
	@SpringBootTest
	@ActiveProfiles("test")
	@Import(TestcontainersConfiguration.class)
	@ContextConfiguration(initializers = ShortSecret.class)
	static class WithShortSecret {
	}

	// 테스트를 돌리는 컴퓨터에 JWT_SECRET이 있어도 보지 않는다
	static class NoSecret implements ApplicationContextInitializer<ConfigurableApplicationContext> {

		@Override
		public void initialize(ConfigurableApplicationContext context) {
			context.getEnvironment().getPropertySources()
					.remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
		}

	}

	static class ShortSecret implements ApplicationContextInitializer<ConfigurableApplicationContext> {

		@Override
		public void initialize(ConfigurableApplicationContext context) {
			TestPropertyValues.of("JWT_SECRET=" + SHORT_SECRET).applyTo(context);
		}

	}

}
