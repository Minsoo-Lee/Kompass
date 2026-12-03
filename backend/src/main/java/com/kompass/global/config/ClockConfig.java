package com.kompass.global.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 한국 시간으로 맞춘 시계(Clock)를 하나 만든다. */
@Configuration(proxyBeanMethods = false)
public class ClockConfig {

	public static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

	@Bean
	public Clock clock() {
		return Clock.system(ZONE);
	}

}
