package com.kompass.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doThrow;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import com.kompass.auth.dto.IssuedTokens;
import com.kompass.auth.dto.LogoutRequest;
import com.kompass.auth.repository.RefreshTokenStore;
import com.kompass.auth.service.LogoutService;
import com.kompass.auth.service.TokenService;
import com.kompass.notification.service.DeviceTokenService;
import com.kompass.support.IntegrationTest;
import com.kompass.user.domain.SocialProvider;
import com.kompass.user.service.UserRegistrationService;

/** 갱신과 로그아웃이 중간에 실패하면 앞에서 지운 것도 되돌려지는지 시험한다. */
// 테스트에 @Transactional을 붙이면 되돌려졌는지 알 수 없으므로 붙이지 않는다
@IntegrationTest
class TokenRollbackTest {

	@MockitoBean
	private Clock clock;

	@MockitoSpyBean
	private RefreshTokenStore refreshTokenStore;

	@MockitoSpyBean
	private DeviceTokenService deviceTokenService;

	@Autowired
	private TokenService tokenService;

	@Autowired
	private LogoutService logoutService;

	@Autowired
	private UserRegistrationService userRegistrationService;

	@Autowired
	private JdbcTemplate jdbc;

	private Long userId;

	private String refreshToken;

	@BeforeEach
	void 로그인해_둔다() {
		Mockito.when(clock.getZone()).thenReturn(ZoneId.of("Asia/Seoul"));
		Mockito.when(clock.instant()).thenReturn(Instant.parse("2026-11-30T12:30:00Z"));
		userId = userRegistrationService.findOrCreate(SocialProvider.KAKAO, "rollback").getId();
		refreshToken = tokenService.issue(userId).refreshToken();
		jdbc.update("""
				INSERT INTO device_tokens (user_id, expo_push_token, platform, created_at, updated_at)
				VALUES (?, 'push', 'IOS', now(), now())""", userId);
	}

	@AfterEach
	void 사용자를_지운다() {
		jdbc.update("DELETE FROM users");
	}

	@Test
	void 새_토큰을_저장하지_못하면_이전_토큰으로_다시_갱신할_수_있다() {
		IllegalStateException failure = new IllegalStateException("저장 실패");
		doThrow(failure).when(refreshTokenStore).save(any(), any(), any());

		assertThatThrownBy(() -> tokenService.refresh(refreshToken)).isSameAs(failure);

		// 지우기까지 간 뒤에 실패했는지 확인한다
		Mockito.verify(refreshTokenStore).delete(any(), any());
		assertThat(count("refresh_tokens")).isEqualTo(1);
		doCallRealMethod().when(refreshTokenStore).save(any(), any(), any());
		IssuedTokens tokens = tokenService.refresh(refreshToken);
		assertThat(tokens.refreshToken()).isNotEqualTo(refreshToken);
		assertThat(count("refresh_tokens")).isEqualTo(1);
	}

	@Test
	void 알림_기기를_지우지_못하면_리프레시_토큰도_남는다() {
		IllegalStateException failure = new IllegalStateException("삭제 실패");
		doThrow(failure).when(deviceTokenService).delete(any(), any());

		assertThatThrownBy(() -> logoutService.logout(userId, new LogoutRequest(refreshToken, "push")))
				.isSameAs(failure);

		Mockito.verify(refreshTokenStore).delete(any(), any());
		assertThat(count("refresh_tokens")).isEqualTo(1);
		assertThat(count("device_tokens")).isEqualTo(1);
		assertThat(tokenService.refresh(refreshToken)).isNotNull();
	}

	private int count(String table) {
		return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
	}

}
