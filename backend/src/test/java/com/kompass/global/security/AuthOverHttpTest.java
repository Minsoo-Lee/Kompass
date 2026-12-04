package com.kompass.global.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.kompass.global.error.ErrorCode;
import com.kompass.support.RandomJwtSecret;
import com.kompass.support.TestcontainersConfiguration;

/** 실제 서버에 실제 액세스 토큰을 보내 401과 403을 시험한다. */
// 요청 처리 스레드를 하나로 두어, 앞 요청의 로그인이 다음 요청에 남으면 드러나게 한다
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = { "server.tomcat.threads.max=1", "server.tomcat.threads.min-spare=1" })
@ActiveProfiles("test")
@Import({ TestcontainersConfiguration.class, AuthOverHttpTest.SampleController.class })
@ContextConfiguration(initializers = RandomJwtSecret.class)
class AuthOverHttpTest {

	private static final Instant NOW = Instant.parse("2026-11-25T12:30:00Z");

	@MockitoBean
	private Clock clock;

	@LocalServerPort
	private int port;

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private AccessTokenProvider accessTokenProvider;

	private HttpClient client;

	@BeforeEach
	void 시계를_고정한다() {
		Mockito.when(clock.getZone()).thenReturn(ZoneId.of("Asia/Seoul"));
		Mockito.when(clock.instant()).thenReturn(NOW);
		client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
	}

	@AfterEach
	void 정리한다() {
		client.close();
		jdbc.update("DELETE FROM users");
	}

	@Test
	void 만료된_토큰은_TOKEN_EXPIRED다() throws Exception {
		String token = token("ACTIVE");
		Mockito.when(clock.instant()).thenReturn(NOW.plusSeconds(1800));

		expectError(send("/over-http/me", token), ErrorCode.TOKEN_EXPIRED);
	}

	@Test
	void 승인_전_사용자는_SIGNUP_NOT_APPROVED다() throws Exception {
		expectError(send("/api/plans", token("PENDING")), ErrorCode.SIGNUP_NOT_APPROVED);
	}

	@Test
	void 피코칭자가_코치_API를_부르면_FORBIDDEN이다() throws Exception {
		expectError(send("/api/coach/signups", token("ACTIVE")), ErrorCode.FORBIDDEN);
	}

	@Test
	void 정상_토큰_다음에_토큰_없이_보내면_UNAUTHORIZED다() throws Exception {
		assertThat(send("/over-http/me", token("ACTIVE")).statusCode()).isEqualTo(200);

		expectError(send("/over-http/me", null), ErrorCode.UNAUTHORIZED);
	}

	private HttpResponse<String> send(String path, String token) throws Exception {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
		if (token != null) {
			request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
		}
		return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
	}

	private String token(String status) {
		return accessTokenProvider.issue(jdbc.queryForObject("""
				INSERT INTO users (role, status, provider, provider_user_id, created_at, updated_at)
				VALUES ('COACHEE', ?, 'KAKAO', 'http', now(), now()) RETURNING id""", Long.class, status));
	}

	private void expectError(HttpResponse<String> response, ErrorCode code) {
		assertThat(response.statusCode()).isEqualTo(code.getStatus().value());
		assertThat(response.headers().firstValue("Content-Type").orElseThrow()).startsWith("application/json");
		JsonNode body = jsonMapper.readTree(response.body());
		assertThat(body.propertyNames()).containsExactlyInAnyOrder("code", "message", "fieldErrors");
		assertThat(body.get("code").asString()).isEqualTo(code.name());
		assertThat(body.get("message").asString()).isEqualTo(code.getMessage());
		assertThat(body.get("fieldErrors").isArray()).isTrue();
		assertThat(body.get("fieldErrors").isEmpty()).isTrue();
	}

	@RestController
	static class SampleController {

		@GetMapping("/over-http/me")
		LoginUser me(@AuthenticationPrincipal LoginUser user) {
			return user;
		}

	}

}
