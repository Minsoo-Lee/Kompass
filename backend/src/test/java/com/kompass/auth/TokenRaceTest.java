package com.kompass.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;

import com.kompass.auth.dto.IssuedTokens;
import com.kompass.auth.dto.LogoutRequest;
import com.kompass.auth.repository.RefreshTokenStore;
import com.kompass.auth.service.LogoutService;
import com.kompass.auth.service.TokenService;
import com.kompass.global.error.BusinessException;
import com.kompass.global.error.ErrorCode;
import com.kompass.support.IntegrationTest;
import com.kompass.user.domain.SocialProvider;
import com.kompass.user.service.UserRegistrationService;

/** 갱신, 로그아웃, 사용자 삭제가 같은 순간에 일어날 때를 시험한다. */
@IntegrationTest
class TokenRaceTest {

	@MockitoBean
	private Clock clock;

	@MockitoSpyBean
	private RefreshTokenStore refreshTokenStore;

	@Autowired
	private TokenService tokenService;

	@Autowired
	private LogoutService logoutService;

	@Autowired
	private UserRegistrationService userRegistrationService;

	@Autowired
	private TransactionTemplate transaction;

	@Autowired
	private JdbcTemplate jdbc;

	private Long userId;

	private String refreshToken;

	@BeforeEach
	void 로그인해_둔다() {
		Mockito.when(clock.getZone()).thenReturn(ZoneId.of("Asia/Seoul"));
		Mockito.when(clock.instant()).thenReturn(Instant.parse("2026-11-30T12:30:00Z"));
		userId = userRegistrationService.findOrCreate(SocialProvider.KAKAO, "race").getId();
		refreshToken = tokenService.issue(userId).refreshToken();
	}

	@AfterEach
	void 사용자를_지운다() {
		jdbc.update("DELETE FROM users");
	}

	@Test
	void 먼저_온_갱신이_끝나기_전에_온_갱신은_실패한다() {
		CompletableFuture<IssuedTokens> second = new CompletableFuture<>();
		IssuedTokens first = transaction.execute(status -> {
			IssuedTokens tokens = tokenService.refresh(refreshToken);
			second.completeAsync(() -> tokenService.refresh(refreshToken));
			waitUntilBlocked();
			return tokens;
		});

		assertInvalid(second);
		assertThat(count("refresh_tokens")).isEqualTo(1);
		assertThat(tokenService.refresh(first.refreshToken())).isNotNull();
	}

	@Test
	void 여러_갱신이_함께_와도_하나만_성공한다() throws Exception {
		int requests = 8;
		CyclicBarrier start = new CyclicBarrier(requests);
		int succeeded = 0;
		try (ExecutorService executor = Executors.newFixedThreadPool(requests)) {
			List<Future<Boolean>> results = new ArrayList<>();
			for (int i = 0; i < requests; i++) {
				results.add(executor.submit(() -> {
					start.await(10, TimeUnit.SECONDS);
					try {
						tokenService.refresh(refreshToken);
						return true;
					}
					catch (BusinessException exception) {
						assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.INVALID_REFRESH_TOKEN);
						return false;
					}
				}));
			}
			for (Future<Boolean> result : results) {
				succeeded += result.get(20, TimeUnit.SECONDS) ? 1 : 0;
			}
		}

		assertThat(succeeded).isEqualTo(1);
		assertThat(count("refresh_tokens")).isEqualTo(1);
	}

	@Test
	void 사용자를_지우는_중에_온_갱신은_401이다() {
		CompletableFuture<IssuedTokens> refresh = new CompletableFuture<>();
		transaction.executeWithoutResult(status -> {
			jdbc.update("DELETE FROM users WHERE id = ?", userId);
			refresh.completeAsync(() -> tokenService.refresh(refreshToken));
			waitUntilBlocked();
		});

		assertInvalid(refresh);
	}

	@Test
	void 갱신_도중에_사용자를_지워도_서로_막히지_않는다() throws Exception {
		CompletableFuture<Integer> deletion = deleteUserAfterTokenDelete();

		assertThat(tokenService.refresh(refreshToken)).isNotNull();

		assertThat(deletion.get(10, TimeUnit.SECONDS)).isEqualTo(1);
		assertThat(count("refresh_tokens")).isZero();
	}

	@Test
	void 로그아웃_도중에_사용자를_지워도_서로_막히지_않는다() throws Exception {
		jdbc.update("""
				INSERT INTO device_tokens (user_id, expo_push_token, platform, created_at, updated_at)
				VALUES (?, 'push', 'IOS', now(), now())""", userId);
		CompletableFuture<Integer> deletion = deleteUserAfterTokenDelete();

		logoutService.logout(userId, new LogoutRequest(refreshToken, "push"));

		assertThat(deletion.get(10, TimeUnit.SECONDS)).isEqualTo(1);
		assertThat(count("device_tokens")).isZero();
	}

	@Test
	void 사용자를_지우는_중에_온_발급은_401이다() {
		CompletableFuture<IssuedTokens> issue = new CompletableFuture<>();
		transaction.executeWithoutResult(status -> {
			jdbc.update("DELETE FROM users WHERE id = ?", userId);
			issue.completeAsync(() -> tokenService.issue(userId));
			waitUntilBlocked();
		});

		assertThatThrownBy(() -> issue.get(10, TimeUnit.SECONDS)).cause()
				.isInstanceOfSatisfying(BusinessException.class,
						exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));
		assertThat(count("refresh_tokens")).isZero();
	}

	@Test
	void 찾은_사용자가_발급_전에_지워졌으면_401이다() {
		jdbc.update("DELETE FROM users WHERE id = ?", userId);

		assertThatThrownBy(() -> tokenService.issue(userId)).isInstanceOfSatisfying(BusinessException.class,
				exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));
	}

	/** 토큰 행을 지운 바로 뒤에 다른 연결에서 사용자를 지우기 시작한다. */
	private CompletableFuture<Integer> deleteUserAfterTokenDelete() {
		CompletableFuture<Integer> deletion = new CompletableFuture<>();
		doAnswer(invocation -> {
			Object deleted = invocation.callRealMethod();
			deletion.completeAsync(() -> jdbc.update("DELETE FROM users WHERE id = ?", userId));
			waitUntilBlocked();
			return deleted;
		}).when(refreshTokenStore).delete(any(), any());
		return deletion;
	}

	private void assertInvalid(CompletableFuture<IssuedTokens> refresh) {
		assertThatThrownBy(() -> refresh.get(10, TimeUnit.SECONDS))
				.cause().isInstanceOfSatisfying(BusinessException.class, exception ->
						assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.INVALID_REFRESH_TOKEN));
	}

	private int count(String table) {
		return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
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
