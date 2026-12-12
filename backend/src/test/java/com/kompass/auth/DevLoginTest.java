package com.kompass.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import com.nimbusds.jwt.SignedJWT;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.kompass.auth.domain.DevAccount;
import com.kompass.support.LocalIntegrationTest;

/** 테스트 로그인을 처음부터 끝까지 시험한다. */
// 시작할 때마다 테스트 계정 SQL을 다시 실행해 처음 상태로 돌린다
@LocalIntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class DevLoginTest {

	private static final Instant NOW = Instant.parse("2026-11-30T12:30:00.123456789Z");

	private static final String REASON = "coach, coachee1, coachee2, newbie 중 하나를 적어 주세요";

	private static final String ACCOUNT_COLUMNS = """
			SELECT role, status, real_name, provider, provider_user_id, approved_at FROM users
			WHERE deleted_at IS NULL ORDER BY provider_user_id""";

	@MockitoBean
	private Clock clock;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JsonMapper jsonMapper;

	@Autowired
	private JdbcTemplate jdbc;

	@BeforeEach
	void 시계를_고정하고_계정을_처음으로_돌린다() {
		Mockito.when(clock.getZone()).thenReturn(ZoneId.of("Asia/Seoul"));
		Mockito.when(clock.instant()).thenReturn(NOW);
		jdbc.update("DELETE FROM users");
		runAccountSql();
	}

	@ParameterizedTest
	@CsvSource({
			"coach,COACH,ACTIVE,테스트코치,404,NOT_FOUND",
			"coachee1,COACHEE,ACTIVE,테스트일,403,FORBIDDEN",
			"coachee2,COACHEE,ACTIVE,테스트이,403,FORBIDDEN",
			"newbie,COACHEE,NAME_REQUIRED,,403,SIGNUP_NOT_APPROVED"
	})
	void 계정마다_로그인되고_받은_토큰으로_인증된다(String account, String role, String status, String realName,
			int coachStatus, String coachCode) throws Exception {
		JsonNode body = login(account);

		assertThat(body.propertyNames()).containsExactlyInAnyOrder("accessToken", "refreshToken", "user");
		JsonNode user = body.get("user");
		assertThat(user.propertyNames()).containsExactlyInAnyOrder("id", "role", "status", "realName", "provider");
		assertThat(user.get("id").isNumber()).isTrue();
		assertThat(user.get("id").asLong()).isEqualTo(userId(account));
		assertThat(user.get("role").asString()).isEqualTo(role);
		assertThat(user.get("status").asString()).isEqualTo(status);
		assertThat(user.get("provider").asString()).isEqualTo("KAKAO");
		if (realName == null) {
			assertThat(user.get("realName").isNull()).isTrue();
		}
		else {
			assertThat(user.get("realName").asString()).isEqualTo(realName);
		}
		String accessToken = body.get("accessToken").asString();
		assertThat(SignedJWT.parse(accessToken).getJWTClaimsSet().getSubject())
				.isEqualTo(String.valueOf(userId(account)));
		// 코치 주소의 답으로 누구로 인증됐는지 안다
		mockMvc.perform(get("/api/coach/nothing")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/coach/nothing").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
				.andExpect(status().is(coachStatus))
				.andExpect(jsonPath("$.code").value(coachCode));
	}

	@Test
	void DB에는_해시만_있고_30일_뒤_만료된다() throws Exception {
		String refreshToken = login("coachee1").get("refreshToken").asString();

		Map<String, Object> row = jdbc.queryForMap("SELECT user_id, token_hash FROM refresh_tokens");
		assertThat(row.get("user_id")).isEqualTo(userId("coachee1"));
		assertThat(row.get("token_hash")).isEqualTo(sha256(refreshToken)).isNotEqualTo(refreshToken);
		assertThat(row.get("token_hash").toString()).matches("[0-9a-f]{64}");
		// 무작위 32바이트
		assertThat(refreshToken).matches("[A-Za-z0-9_-]{43}");
		assertThat(time("expires_at")).isEqualTo("2026-12-30T21:30:00.123456+09:00");
		assertThat(time("created_at")).isEqualTo("2026-11-30T21:30:00.123456+09:00");
	}

	@Test
	void 여러_번_로그인하면_행이_각각_생긴다() throws Exception {
		String first = login("coachee1").get("refreshToken").asString();
		String second = login("coachee1").get("refreshToken").asString();

		assertThat(first).isNotEqualTo(second);
		assertThat(jdbc.queryForList("SELECT token_hash FROM refresh_tokens", String.class))
				.containsExactlyInAnyOrder(sha256(first), sha256(second));
		assertThat(jdbc.queryForObject("SELECT count(*) FROM users", Integer.class)).isEqualTo(4);
	}

	@Test
	void 자세한_로그를_켜도_토큰이_남지_않는다(CapturedOutput output) throws Exception {
		LoggingSystem logging = LoggingSystem.get(getClass().getClassLoader());
		logging.setLogLevel("org.springframework.web", LogLevel.TRACE);
		JsonNode body;
		try {
			body = login("coach");
		}
		finally {
			logging.setLogLevel("org.springframework.web", null);
		}

		// 응답을 적는 로그가 실제로 켜졌는지 먼저 본다
		assertThat(output.getAll()).contains("LoginResponse[userId=")
				.doesNotContain(body.get("accessToken").asString())
				.doesNotContain(body.get("refreshToken").asString());
	}

	@ParameterizedTest
	@EnumSource
	void 지운_뒤_로그인하면_처음_상태로_다시_만든다(DevAccount account) throws Exception {
		List<Map<String, Object>> initial = accounts();
		String providerUserId = "dev-" + account.getAccount();
		jdbc.update("DELETE FROM users WHERE provider_user_id = ?", providerUserId);

		login(account.getAccount());

		assertThat(accounts()).isEqualTo(initial);
		assertThat(jdbc.queryForObject("SELECT created_at FROM users WHERE provider_user_id = ?",
				OffsetDateTime.class, providerUserId)).isEqualTo("2026-11-30T21:30:00.123456+09:00");
		// 실명을 받은 상태로 만든 계정은 실명 제출 시각도 지금이다
		assertThat(jdbc.queryForObject("SELECT name_created_at FROM users WHERE provider_user_id = ?",
				OffsetDateTime.class, providerUserId))
				.isEqualTo(account == DevAccount.NEWBIE ? null : OffsetDateTime.parse("2026-11-30T21:30:00.123456+09:00"));
	}

	@Test
	void 코치가_거절한_newbie는_다시_로그인하면_처음_상태로_만든다() throws Exception {
		List<Map<String, Object>> initial = accounts();
		String newbieToken = login("newbie").get("accessToken").asString();
		mockMvc.perform(put("/api/users/me/name").header(HttpHeaders.AUTHORIZATION, "Bearer " + newbieToken)
				.contentType(MediaType.APPLICATION_JSON).content("{\"realName\":\"새사람\"}"))
				.andExpect(status().isOk());
		long old = userId("newbie");
		String coachToken = login("coach").get("accessToken").asString();

		mockMvc.perform(post("/api/coach/signups/{userId}/reject", old)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + coachToken))
				.andExpect(status().isNoContent());

		JsonNode user = login("newbie").get("user");
		assertThat(user.get("id").asLong()).isNotEqualTo(old);
		assertThat(user.get("status").asString()).isEqualTo("NAME_REQUIRED");
		assertThat(accounts()).isEqualTo(initial);
	}

	@Test
	void 소프트_삭제한_계정도_새로_만든다() throws Exception {
		List<Map<String, Object>> initial = accounts();
		long old = userId("newbie");
		jdbc.update("UPDATE users SET deleted_at = now(), status = 'PENDING' WHERE id = ?", old);

		assertThat(login("newbie").get("user").get("id").asLong()).isNotEqualTo(old);

		assertThat(accounts()).isEqualTo(initial);
	}

	@Test
	void 지우지_않으면_바뀐_상태가_그대로다() throws Exception {
		jdbc.update("UPDATE users SET status = 'PENDING', real_name = '새이름' WHERE provider_user_id = 'dev-newbie'");

		JsonNode user = login("newbie").get("user");

		assertThat(user.get("status").asString()).isEqualTo("PENDING");
		assertThat(user.get("realName").asString()).isEqualTo("새이름");
	}

	@Test
	void SQL은_여러_번_실행해도_이미_있는_계정을_바꾸지_않는다() {
		jdbc.update("UPDATE users SET status = 'PENDING', real_name = '새이름' WHERE provider_user_id = 'dev-newbie'");
		List<Map<String, Object>> before = jdbc.queryForList("SELECT * FROM users ORDER BY id");

		runAccountSql();

		assertThat(jdbc.queryForList("SELECT * FROM users ORDER BY id")).isEqualTo(before);
	}

	@Test
	void SQL과_자바의_계정_값이_같다() {
		List<String> sql = jdbc.query(ACCOUNT_COLUMNS, (row, number) -> {
			OffsetDateTime approvedAt = row.getObject("approved_at", OffsetDateTime.class);
			return describe(row.getString("role"), row.getString("status"), row.getString("real_name"),
					row.getString("provider"), row.getString("provider_user_id"),
					approvedAt == null ? null : approvedAt.toInstant());
		});

		List<String> java = new ArrayList<>();
		for (DevAccount account : DevAccount.values()) {
			var user = account.getInitial();
			java.add(describe(user.role(), user.status(), user.realName(), user.provider(), user.providerUserId(),
					user.approvedAt() == null ? null : user.approvedAt().toInstant()));
		}
		assertThat(sql).hasSize(4).containsExactlyInAnyOrderElementsOf(java);
	}

	@Test
	void Flyway가_반복_마이그레이션으로_실행했다() {
		assertThat(jdbc.queryForObject("""
				SELECT success FROM flyway_schema_history
				WHERE version IS NULL AND script = 'R__dev_accounts.sql'""", Boolean.class)).isTrue();
	}

	@ParameterizedTest
	@ValueSource(strings = { "{}", "{\"account\":null}", "{\"account\":\"\"}", "{\"account\":\"  \"}",
			"{\"account\":\"unknown\"}", "{\"account\":\"COACH\"}", "{\"account\":\" coach\"}",
			"{\"account\":\"dev-coach\"}", "{\"account\":1}" })
	void 잘못된_account는_400이다(String body) throws Exception {
		expectInvalid(body)
				.andExpect(jsonPath("$.fieldErrors.length()").value(1))
				.andExpect(jsonPath("$.fieldErrors[0].field").value("account"))
				.andExpect(jsonPath("$.fieldErrors[0].reason").value(REASON));
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "{", "null" })
	void 본문을_읽을_수_없으면_칸_오류_없이_400이다(String body) throws Exception {
		expectInvalid(body).andExpect(jsonPath("$.fieldErrors").isEmpty());
	}

	@Test
	void 지운_계정으로_동시에_로그인해도_모두_성공하고_계정은_하나다() throws Exception {
		int threads = 5;
		CyclicBarrier barrier = new CyclicBarrier(threads);
		jdbc.update("DELETE FROM users WHERE provider_user_id = 'dev-newbie'");
		Callable<Long> task = () -> {
			barrier.await(10, TimeUnit.SECONDS);
			return login("newbie").get("user").get("id").asLong();
		};

		List<Long> ids = new ArrayList<>();
		try (ExecutorService executor = Executors.newFixedThreadPool(threads)) {
			for (Future<Long> future : executor.invokeAll(List.of(task, task, task, task, task))) {
				ids.add(future.get());
			}
		}

		assertThat(ids).hasSize(threads).containsOnly(userId("newbie"));
		assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens", Integer.class)).isEqualTo(threads);
	}

	private ResultActions expectInvalid(String body) throws Exception {
		ResultActions result = send(body)
				.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.length()").value(3))
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.message").value("입력한 내용을 확인해 주세요"));
		assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens", Integer.class)).isZero();
		return result;
	}

	private JsonNode login(String account) throws Exception {
		return jsonMapper.readTree(send("{\"account\":\"" + account + "\"}")
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
	}

	private ResultActions send(String body) throws Exception {
		return mockMvc.perform(post("/api/dev/login").contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private void runAccountSql() {
		ResourceDatabasePopulator populator = new ResourceDatabasePopulator(
				new ClassPathResource("db/local/R__dev_accounts.sql"));
		populator.setSqlScriptEncoding("UTF-8");
		populator.execute(jdbc.getDataSource());
	}

	private List<Map<String, Object>> accounts() {
		return jdbc.queryForList(ACCOUNT_COLUMNS);
	}

	private long userId(String account) {
		return jdbc.queryForObject("SELECT id FROM users WHERE provider_user_id = ? AND deleted_at IS NULL",
				Long.class, "dev-" + account);
	}

	private OffsetDateTime time(String column) {
		return jdbc.queryForObject("SELECT " + column + " FROM refresh_tokens", OffsetDateTime.class);
	}

	private static String describe(Object... values) {
		return Arrays.toString(values);
	}

	private static String sha256(String text) throws Exception {
		return HexFormat.of().formatHex(
				MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
	}

}
