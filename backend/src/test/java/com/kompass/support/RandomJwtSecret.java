package com.kompass.support;

import java.security.SecureRandom;
import java.util.Base64;

import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

/** 테스트용 토큰 서명 키를 실행할 때마다 무작위로 만들어 넣는다. */
public class RandomJwtSecret implements ApplicationContextInitializer<ConfigurableApplicationContext> {

	@Override
	public void initialize(ConfigurableApplicationContext context) {
		TestPropertyValues.of("JWT_SECRET=" + generate()).applyTo(context);
	}

	public static String generate() {
		byte[] bytes = new byte[32];
		new SecureRandom().nextBytes(bytes);
		return Base64.getEncoder().encodeToString(bytes);
	}

}
