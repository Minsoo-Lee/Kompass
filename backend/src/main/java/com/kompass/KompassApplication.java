package com.kompass;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

import com.kompass.global.config.ClockConfig;

/** 서버를 시작하는 클래스. */
// 로그인은 JWT로만 하므로 자동으로 만들어지는 기본 사용자와 비밀번호를 끈다
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class KompassApplication {

	public static void main(String[] args) {
		// bootRun과 jar 실행 모두 여기를 거친다. 로그 시각까지 맞도록 가장 먼저 정한다
		TimeZone.setDefault(TimeZone.getTimeZone(ClockConfig.ZONE));
		SpringApplication.run(KompassApplication.class, args);
	}

}
