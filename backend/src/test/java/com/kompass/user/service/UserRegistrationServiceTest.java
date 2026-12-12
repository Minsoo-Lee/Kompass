package com.kompass.user.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import com.kompass.support.IntegrationTest;
import com.kompass.user.domain.SocialProvider;
import com.kompass.user.domain.User;
import com.kompass.user.domain.UserRole;
import com.kompass.user.domain.UserStatus;

/** 사용자를 찾거나 만드는 일을 시험한다. */
@IntegrationTest
class UserRegistrationServiceTest {

	@MockitoBean
	private Clock clock;

	@Autowired
	private UserRegistrationService service;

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
	void 처음이면_실명_입력_전_피코칭자로_만든다() {
		User user = service.findOrCreate(SocialProvider.GOOGLE, "g-1");

		assertThat(user.getRole()).isEqualTo(UserRole.COACHEE);
		assertThat(user.getStatus()).isEqualTo(UserStatus.NAME_REQUIRED);
		assertThat(user.getRealName()).isNull();
		assertThat(user.getProvider()).isEqualTo(SocialProvider.GOOGLE);
		assertThat(user.getCreatedAt()).isEqualTo("2026-11-30T21:30:00.123456+09:00");
		assertThat(user.getUpdatedAt()).isEqualTo("2026-11-30T21:30:00.123456+09:00");
		Map<String, Object> row = jdbc.queryForMap("SELECT * FROM users");
		assertThat(row.get("provider_user_id")).isEqualTo("g-1");
		assertThat(row.get("approved_at")).isNull();
		assertThat(row.get("name_created_at")).isNull();
		assertThat(row.get("apple_refresh_token")).isNull();
	}

	@Test
	void 이미_있으면_바꾸지_않고_돌려준다() {
		Long id = service.findOrCreate(SocialProvider.KAKAO, "k-1").getId();
		jdbc.update("UPDATE users SET status = 'ACTIVE', role = 'COACH', real_name = '김민지'");

		User found = service.findOrCreate(SocialProvider.KAKAO, "k-1");

		assertThat(found.getId()).isEqualTo(id);
		assertThat(found.getRole()).isEqualTo(UserRole.COACH);
		assertThat(found.getStatus()).isEqualTo(UserStatus.ACTIVE);
		assertThat(found.getRealName()).isEqualTo("김민지");
	}

	@Test
	void 소셜_서비스가_다르면_다른_사람이다() {
		assertThat(service.findOrCreate(SocialProvider.KAKAO, "same").getId())
				.isNotEqualTo(service.findOrCreate(SocialProvider.APPLE, "same").getId());
	}

	@Test
	void 소프트_삭제한_사람은_새로_만든다() {
		Long old = service.findOrCreate(SocialProvider.KAKAO, "k-1").getId();
		jdbc.update("UPDATE users SET deleted_at = now()");

		assertThat(service.findOrCreate(SocialProvider.KAKAO, "k-1").getId()).isNotEqualTo(old);
	}

	// 먼저 온 요청이 커밋하기 전에 뒤 요청이 같은 행을 넣으려다 기다리는 상황을 만든다
	@Test
	void 동시에_처음_로그인하면_먼저_만든_사람을_함께_쓴다() throws Exception {
		CompletableFuture<User> second = new CompletableFuture<>();
		User first = transaction.execute(status -> {
			User created = service.findOrCreate(SocialProvider.KAKAO, "race");
			second.completeAsync(() -> service.findOrCreate(SocialProvider.KAKAO, "race"));
			waitUntilBlocked();
			return created;
		});

		assertThat(second.get(10, TimeUnit.SECONDS).getId()).isEqualTo(first.getId());
		assertThat(jdbc.queryForObject("SELECT count(*) FROM users", Integer.class)).isEqualTo(1);
	}

	private void waitUntilBlocked() {
		long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
		while (System.nanoTime() < deadline) {
			Integer waiting = jdbc.queryForObject("""
					SELECT count(*) FROM pg_locks WHERE NOT granted""", Integer.class);
			if (waiting > 0) {
				return;
			}
			Thread.onSpinWait();
		}
		throw new AssertionError("뒤 요청이 기다리지 않았다");
	}

}
