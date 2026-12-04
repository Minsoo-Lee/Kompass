package com.kompass.global.config;

import java.util.List;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.context.EnvironmentAware;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** 운영에 필요한 환경 변수가 빠졌거나 비어 있으면 시작을 멈춘다. */
// 설정 파일의 ${이름}은 값이 없으면 오류 없이 글자 그대로 쓰이기 때문에 따로 확인한다
@Component
@Profile("prod")
class ProdEnvironmentCheck implements BeanFactoryPostProcessor, EnvironmentAware {

	private static final List<String> REQUIRED = List.of(
			"POSTGRES_HOST", "POSTGRES_PORT", "POSTGRES_DB", "POSTGRES_USER", "POSTGRES_PASSWORD",
			"JWT_SECRET");

	private Environment environment;

	@Override
	public void setEnvironment(Environment environment) {
		this.environment = environment;
	}

	@Override
	public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) {
		List<String> missing = REQUIRED.stream()
				.filter(name -> !StringUtils.hasText(environment.getProperty(name)))
				.toList();
		if (!missing.isEmpty()) {
			throw new IllegalStateException("환경 변수가 없습니다: " + String.join(", ", missing));
		}
	}

}
