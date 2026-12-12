package com.kompass.user.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.concurrent.CompletableFuture;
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
import com.kompass.user.dto.SignupResponse;
import com.kompass.user.dto.UserResponse;

/** 코치의 가입 승인 대기 목록, 승인, 거절을 시험한다. */
@IntegrationTest
class SignupServiceTest {

	@MockitoBean
	private Clock clock;

	@Autowired
	private SignupService service;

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
	void 대기_목록은_가입_승인_대기만_오래_기다린_순이다() {
		long late = user("PENDING", "늦게", "2026-11-29T10:00:00+09:00");
		long early = user("PENDING", "먼저", "2026-11-28T10:00:00+09:00");
		long sameTimeLater = user("PENDING", "같은시각", "2026-11-29T10:00:00+09:00");
		user("NAME_REQUIRED", null, "2026-11-27T10:00:00+09:00");
		user("ACTIVE", "활성", "2026-11-27T10:00:00+09:00");
		long deleted = user("PENDING", "지움", "2026-11-27T10:00:00+09:00");
		jdbc.update("UPDATE users SET deleted_at = now() WHERE id = ?", deleted);
		jdbc.update("UPDATE users SET provider = 'APPLE' WHERE id = ?", early);

		// DB에서 읽은 시각은 UTC일 수 있어 순간으로 비교한다. 한국 시간 형식은 API 테스트가 본다
		assertThat(service.list())
				.extracting(SignupResponse::userId, SignupResponse::realName, SignupResponse::provider,
						response -> response.requestedAt().toInstant())
				.containsExactly(
						tuple(early, "먼저", SocialProvider.APPLE, Instant.parse("2026-11-28T01:00:00Z")),
						tuple(late, "늦게", SocialProvider.KAKAO, Instant.parse("2026-11-29T01:00:00Z")),
						tuple(sameTimeLater, "같은시각", SocialProvider.KAKAO, Instant.parse("2026-11-29T01:00:00Z")));
	}

	@Test
	void 순서와_요청_시각은_첫_로그인이_아니라_실명_제출_시각을_따른다() {
		long slow = user("PENDING", "늦게냄", "2026-11-20T10:00:00+09:00");
		jdbc.update("UPDATE users SET name_created_at = '2026-11-29T15:00:00+09:00' WHERE id = ?", slow);
		long fast = user("PENDING", "먼저냄", "2026-11-25T10:00:00+09:00");

		assertThat(service.list())
				.extracting(SignupResponse::userId, response -> response.requestedAt().toInstant())
				.containsExactly(
						tuple(fast, Instant.parse("2026-11-25T01:00:00Z")),
						tuple(slow, Instant.parse("2026-11-29T06:00:00Z")));
	}

	@Test
	void 대기자가_없으면_빈_목록이다() {
		assertThat(service.list()).isEmpty();
	}

	@Test
	void 승인하면_활성이_되고_승인_시각을_넣는다() {
		long id = user("PENDING", "김민지", "2026-11-28T10:00:00+09:00");

		UserResponse response = service.approve(id);

		assertThat(response)
				.isEqualTo(new UserResponse(id, UserRole.COACHEE, UserStatus.ACTIVE, "김민지", SocialProvider.KAKAO));
		assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, id))
				.isEqualTo("ACTIVE");
		assertThat(time("approved_at", id)).isEqualTo("2026-11-30T21:30:00.123456+09:00");
		assertThat(time("updated_at", id)).isEqualTo("2026-11-30T21:30:00.123456+09:00");
	}

	@ParameterizedTest
	@CsvSource({ "COACHEE,NAME_REQUIRED,", "COACHEE,ACTIVE,김민지", "COACH,ACTIVE,코치" })
	void 대기가_아니면_409이고_바꾸거나_지우지_않는다(String role, String status, String name) {
		long id = userAs(role, status, name);

		assertError(() -> service.approve(id), ErrorCode.NOT_PENDING_SIGNUP);
		assertError(() -> service.reject(id), ErrorCode.NOT_PENDING_SIGNUP);

		assertThat(jdbc.queryForMap("SELECT status, approved_at FROM users WHERE id = ?", id))
				.containsEntry("status", status).containsEntry("approved_at", null);
	}

	@Test
	void 없거나_소프트_삭제한_사용자는_404다() {
		long deleted = user("PENDING", "지움", "2026-11-28T10:00:00+09:00");
		jdbc.update("UPDATE users SET deleted_at = now() WHERE id = ?", deleted);

		assertError(() -> service.approve(deleted), ErrorCode.NOT_FOUND);
		assertError(() -> service.reject(deleted), ErrorCode.NOT_FOUND);
		assertError(() -> service.approve(deleted + 1000), ErrorCode.NOT_FOUND);
		assertError(() -> service.reject(deleted + 1000), ErrorCode.NOT_FOUND);
		assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, deleted))
				.isEqualTo("PENDING");
	}

	@Test
	void 거절하면_사용자와_딸린_행을_실제로_지운다() {
		long id = user("PENDING", "김민지", "2026-11-28T10:00:00+09:00");
		long other = user("PENDING", "다른이", "2026-11-28T10:00:00+09:00");
		for (long userId : new long[] { id, other }) {
			jdbc.update("""
					INSERT INTO refresh_tokens (user_id, token_hash, expires_at, created_at, updated_at)
					VALUES (?, md5(random()::text), now() + interval '1 day', now(), now())""", userId);
			jdbc.update("""
					INSERT INTO device_tokens (user_id, expo_push_token, platform, created_at, updated_at)
					VALUES (?, md5(random()::text), 'IOS', now(), now())""", userId);
		}

		service.reject(id);

		assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE id = ?", Integer.class, id)).isZero();
		assertThat(jdbc.queryForList("SELECT user_id FROM refresh_tokens", Long.class)).containsExactly(other);
		assertThat(jdbc.queryForList("SELECT user_id FROM device_tokens", Long.class)).containsExactly(other);
		assertError(() -> service.reject(id), ErrorCode.NOT_FOUND);
	}

	@Test
	void 승인하는_중에_온_거절은_409다() {
		long id = user("PENDING", "김민지", "2026-11-28T10:00:00+09:00");
		CompletableFuture<Void> reject = new CompletableFuture<>();

		transaction.executeWithoutResult(status -> {
			service.approve(id);
			reject.completeAsync(() -> {
				service.reject(id);
				return null;
			});
			waitUntilBlocked();
		});

		assertFailed(reject, ErrorCode.NOT_PENDING_SIGNUP);
		assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, id))
				.isEqualTo("ACTIVE");
	}

	@Test
	void 거절하는_중에_온_승인은_404다() {
		long id = user("PENDING", "김민지", "2026-11-28T10:00:00+09:00");
		CompletableFuture<UserResponse> approve = new CompletableFuture<>();

		transaction.executeWithoutResult(status -> {
			service.reject(id);
			approve.completeAsync(() -> service.approve(id));
			waitUntilBlocked();
		});

		assertFailed(approve, ErrorCode.NOT_FOUND);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM users", Integer.class)).isZero();
	}

	@Test
	void 승인하는_중에_온_승인은_409다() {
		long id = user("PENDING", "김민지", "2026-11-28T10:00:00+09:00");
		CompletableFuture<UserResponse> second = new CompletableFuture<>();

		transaction.executeWithoutResult(status -> {
			service.approve(id);
			second.completeAsync(() -> service.approve(id));
			waitUntilBlocked();
		});

		assertFailed(second, ErrorCode.NOT_PENDING_SIGNUP);
	}

	// 실명을 낸 상태면 실명 제출 시각을 만든 시각과 같게 둔다
	private long user(String status, String realName, String createdAt) {
		return jdbc.queryForObject("""
				INSERT INTO users (role, status, real_name, provider, provider_user_id, name_created_at,
					created_at, updated_at)
				VALUES ('COACHEE', ?, ?, 'KAKAO', gen_random_uuid()::text,
					CASE WHEN ? = 'NAME_REQUIRED' THEN NULL ELSE ?::timestamptz END, ?::timestamptz, ?::timestamptz)
				RETURNING id""", Long.class, status, realName, status, createdAt, createdAt, createdAt);
	}

	private long userAs(String role, String status, String realName) {
		return jdbc.queryForObject("""
				INSERT INTO users (role, status, real_name, provider, provider_user_id, created_at, updated_at)
				VALUES (?, ?, ?, 'KAKAO', gen_random_uuid()::text, now(), now()) RETURNING id""",
				Long.class, role, status, realName);
	}

	private OffsetDateTime time(String column, long id) {
		return jdbc.queryForObject("SELECT " + column + " FROM users WHERE id = ?", OffsetDateTime.class, id);
	}

	private static void assertError(Runnable call, ErrorCode code) {
		assertThatThrownBy(call::run).isInstanceOfSatisfying(BusinessException.class,
				exception -> assertThat(exception.getErrorCode()).isEqualTo(code));
	}

	private static void assertFailed(CompletableFuture<?> future, ErrorCode code) {
		assertThatThrownBy(() -> future.get(10, TimeUnit.SECONDS)).cause()
				.isInstanceOfSatisfying(BusinessException.class,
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
