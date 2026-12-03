package com.kompass.global.security;

import jakarta.servlet.DispatcherType;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

import tools.jackson.databind.json.JsonMapper;

/** 어떤 주소를 누가 부를 수 있는지 정한다. */
@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

	private static final String[] PUBLIC_PATHS = { "/actuator/health" };

	private static final String[] SWAGGER_PATHS = {
			"/swagger-ui.html",
			"/swagger-ui/**",
			"/v3/api-docs",
			"/v3/api-docs.yaml",
			"/v3/api-docs/**"
	};

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, Environment environment, JsonMapper jsonMapper)
			throws Exception {
		boolean prod = environment.acceptsProfiles(Profiles.of("prod"));
		SecurityErrorResponder errorResponder = new SecurityErrorResponder(jsonMapper);
		return http
				.csrf(AbstractHttpConfigurer::disable)
				.formLogin(AbstractHttpConfigurer::disable)
				.httpBasic(AbstractHttpConfigurer::disable)
				.logout(AbstractHttpConfigurer::disable)
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(auth -> {
					// 열린 주소에서 난 오류(404, 500)가 401로 바뀌지 않게 한다. /error를 직접 부르면 401이다
					auth.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll();
					auth.requestMatchers(PUBLIC_PATHS).permitAll();
					// 운영에서는 Swagger를 열지 않는다
					if (!prod) {
						auth.requestMatchers(SWAGGER_PATHS).permitAll();
					}
					auth.anyRequest().authenticated();
				})
				.exceptionHandling(handling -> handling
						.authenticationEntryPoint(errorResponder)
						.accessDeniedHandler(errorResponder))
				.build();
	}

}
