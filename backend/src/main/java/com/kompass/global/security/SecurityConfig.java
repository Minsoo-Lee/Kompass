package com.kompass.global.security;

import static com.kompass.global.security.LoginUser.COACH;
import static com.kompass.global.security.LoginUser.COACHEE;

import java.util.stream.Stream;

import jakarta.servlet.DispatcherType;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

import tools.jackson.databind.json.JsonMapper;

import com.kompass.user.repository.UserRepository;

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
	SecurityFilterChain securityFilterChain(HttpSecurity http, Environment environment, JsonMapper jsonMapper,
			AccessTokenProvider accessTokenProvider, UserRepository userRepository) throws Exception {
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
					// 실수로 prod와 함께 켜도 테스트 로그인은 열리지 않는다
					if (environment.acceptsProfiles(Profiles.of("local & !prod"))) {
						auth.requestMatchers(HttpMethod.POST, "/api/dev/login").permitAll();
					}
					apiRules(auth);
				})
				.exceptionHandling(handling -> handling
						.authenticationEntryPoint(errorResponder)
						.accessDeniedHandler(errorResponder))
				.addFilterBefore(new JwtAuthenticationFilter(accessTokenProvider, userRepository),
						AnonymousAuthenticationFilter.class)
				.build();
	}

	/** docs/api-spec.md 1장의 권한. 먼저 적은 규칙이 이기므로 {} 주소보다 정해진 주소를 먼저 적는다. */
	private static void apiRules(
			AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry auth) {
		// 로그인
		auth.requestMatchers(HttpMethod.POST, "/api/auth/logout").hasAnyAuthority(COACHEE, COACH);
		auth.requestMatchers(HttpMethod.POST, "/api/auth/refresh", "/api/auth/{provider}").permitAll();
		// 코치의 탈퇴는 서비스가 COACH_CANNOT_WITHDRAW로 거절한다
		auth.requestMatchers(HttpMethod.DELETE, "/api/users/me").hasAnyAuthority(COACHEE, COACH);

		// 가입과 알림 기기
		reading(auth, "/api/users/me").authenticated();
		auth.requestMatchers(HttpMethod.PUT, "/api/users/me/name", "/api/devices").authenticated();

		// 코치. 표에 없는 코치 주소도 모든 메서드에서 막는다
		auth.requestMatchers("/api/coach/**").hasAuthority(COACH);

		// 피코칭자
		reading(auth, "/api/plans", "/api/plans/current").hasAuthority(COACHEE);
		auth.requestMatchers(HttpMethod.POST,
				"/api/plans", "/api/plans/{planId}/stop", "/api/plans/{planId}/review").hasAuthority(COACHEE);
		auth.requestMatchers(HttpMethod.PUT,
				"/api/plans/{planId}", "/api/plans/{planId}/records/{date}").hasAuthority(COACHEE);

		// 본인 또는 코치. 본인의 계획인지는 서비스가 확인한다
		reading(auth, "/api/plans/{planId}", "/api/plans/{planId}/records").hasAnyAuthority(COACHEE, COACH);

		// 표에 없는 나머지 주소는 승인된 사용자에게만 404가 보인다
		auth.anyRequest().hasAnyAuthority(COACHEE, COACH);
	}

	// Spring MVC는 HEAD 요청에도 GET 컨트롤러를 실행하므로 같은 권한을 준다
	private static AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizedUrl reading(
			AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry auth,
			String... paths) {
		return auth.requestMatchers(Stream.of(HttpMethod.GET, HttpMethod.HEAD)
				.flatMap(method -> Stream.of(paths)
						.map(path -> PathPatternRequestMatcher.withDefaults().matcher(method, path)))
				.toArray(RequestMatcher[]::new));
	}

}
