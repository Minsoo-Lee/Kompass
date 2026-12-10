package com.kompass.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import com.kompass.global.error.BusinessException;
import com.kompass.global.error.ErrorCode;
import com.kompass.support.IntegrationTest;
import com.kompass.user.domain.SocialProvider;
import com.kompass.user.domain.UserRole;
import com.kompass.user.domain.UserStatus;
import com.kompass.user.dto.UserResponse;

/** 내 정보 조회와 실명 입력을 시험한다. */
@IntegrationTest
class UserServiceTest {

	@MockitoBean
	private Clock clock;

	@Autowired
	private UserService service;

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private TransactionTemplate transaction;

	@BeforeEach
	void 시계를_고정한다() {
		Mockito.when(clock.getZone()).thenReturn(ZoneId.of("Asia/Seoul"));
		Mockito.when(clock.instant()).thenReturn(Instant.parse("2026-11-30T12:30:00.123456789Z"));
	}

	@AfterEach
	void 사용자를_지운다() {
		jdbc.update("DELETE FROM users");
	}

	@Test
	void 내_정보를_돌려준다() {
		long id = user("COACHEE", "ACTIVE", "김민지");

		assertThat(service.getMe(id))
				.isEqualTo(new UserResponse(id, UserRole.COACHEE, UserStatus.ACTIVE, "김민지", SocialProvider.KAKAO));
	}

	@Test
	void 실명을_저장하고_가입_승인_대기로_바꾼다() {
		long id = user("COACHEE", "NAME_REQUIRED", null);

		UserResponse response = service.setName(id, "김민지");

		assertThat(response)
				.isEqualTo(new UserResponse(id, UserRole.COACHEE, UserStatus.PENDING, "김민지", SocialProvider.KAKAO));
		Map<String, Object> row = jdbc.queryForMap("SELECT * FROM users WHERE id = ?", id);
		assertThat(row.get("real_name")).isEqualTo("김민지");
		assertThat(row.get("status")).isEqualTo("PENDING");
		assertThat(jdbc.queryForObject("SELECT updated_at FROM users WHERE id = ?", OffsetDateTime.class, id))
				.isEqualTo("2026-11-30T21:30:00.123456+09:00");
	}

	@ParameterizedTest
	@CsvSource({ "COACHEE,PENDING,김민지", "COACHEE,ACTIVE,김민지", "COACH,ACTIVE,코치" })
	void 실명_입력_전이_아니면_409이고_바꾸지_않는다(String role, String status, String name) {
		long id = user(role, status, name);

		assertError(() -> service.setName(id, "다른이름"), ErrorCode.NAME_ALREADY_SET);

		assertThat(jdbc.queryForMap("SELECT real_name, status FROM users WHERE id = ?", id))
				.containsEntry("real_name", name).containsEntry("status", status);
	}

	@Test
	void 지운_사용자는_401이다() {
		long id = user("COACHEE", "NAME_REQUIRED", null);
		jdbc.update("UPDATE users SET deleted_at = now() WHERE id = ?", id);

		assertError(() -> service.getMe(id), ErrorCode.UNAUTHORIZED);
		assertError(() -> service.setName(id, "김민지"), ErrorCode.UNAUTHORIZED);
		assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, id))
				.isEqualTo("NAME_REQUIRED");
	}

	@Test
	void 먼저_온_요청이_끝나기_전에_온_요청은_409다() {
		long id = user("COACHEE", "NAME_REQUIRED", null);
		CompletableFuture<UserResponse> second = new CompletableFuture<>();

		transaction.executeWithoutResult(status -> {
			service.setName(id, "첫째");
			second.completeAsync(() -> service.setName(id, "둘째"));
			waitUntilBlocked();
		});

		assertThatThrownBy(() -> second.get(10, TimeUnit.SECONDS)).cause()
				.isInstanceOfSatisfying(BusinessException.class,
						exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NAME_ALREADY_SET));
		assertThat(jdbc.queryForObject("SELECT real_name FROM users WHERE id = ?", String.class, id))
				.isEqualTo("첫째");
	}

	@Test
	void 여러_요청이_함께_와도_하나만_성공한다() throws Exception {
		long id = user("COACHEE", "NAME_REQUIRED", null);
		int requests = 8;
		CyclicBarrier start = new CyclicBarrier(requests);
		int succeeded = 0;
		try (ExecutorService executor = Executors.newFixedThreadPool(requests)) {
			List<Future<Boolean>> results = new ArrayList<>();
			for (int i = 0; i < requests; i++) {
				String name = "이름" + i;
				results.add(executor.submit(() -> {
					start.await(10, TimeUnit.SECONDS);
					try {
						service.setName(id, name);
						return true;
					}
					catch (BusinessException exception) {
						assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NAME_ALREADY_SET);
						return false;
					}
				}));
			}
			for (Future<Boolean> result : results) {
				succeeded += result.get(20, TimeUnit.SECONDS) ? 1 : 0;
			}
		}

		assertThat(succeeded).isEqualTo(1);
		assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, id))
				.isEqualTo("PENDING");
	}

	private long user(String role, String status, String realName) {
		return jdbc.queryForObject("""
				INSERT INTO users (role, status, real_name, provider, provider_user_id, created_at, updated_at)
				VALUES (?, ?, ?, 'KAKAO', gen_random_uuid()::text, now(), now()) RETURNING id""",
				Long.class, role, status, realName);
	}

	private static void assertError(Runnable call, ErrorCode code) {
		assertThatThrownBy(call::run).isInstanceOfSatisfying(BusinessException.class,
				exception -> assertThat(exception.getErrorCode()).isEqualTo(code));
	}

	private void waitUntilBlocked() {
		long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
		while (System.nanoTime() < deadline) {
			if (jdbc.queryForObject("SELECT count(*) FROM pg_locks WHERE NOT granted", Integer.class) > 0) {
				return;
			}
			Thread.onSpinWait();
		}
		throw new AssertionError("뒤 요청이 기다리지 않았다");
	}

}
