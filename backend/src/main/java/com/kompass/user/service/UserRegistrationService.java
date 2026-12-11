package com.kompass.user.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.kompass.global.error.BusinessException;
import com.kompass.global.error.ErrorCode;
import com.kompass.user.domain.SocialProvider;
import com.kompass.user.domain.User;
import com.kompass.user.repository.UserRepository;

/** 로그인한 사람의 계정을 찾고, 없으면 만든다. */
@Service
public class UserRegistrationService {

	private final UserRepository userRepository;

	private final Clock clock;

	UserRegistrationService(UserRepository userRepository, Clock clock) {
		this.userRepository = userRepository;
		this.clock = clock;
	}

	@Transactional
	public User findOrCreate(SocialProvider provider, String providerUserId) {
		return findOrCreate(NewUser.firstLogin(provider, providerUserId));
	}

	/** 이미 있으면 그대로 돌려주고, 없을 때만 받은 상태로 만든다. 처음 상태를 직접 정하는 것은 테스트 로그인뿐이다. */
	@Transactional
	public User findOrCreate(NewUser newUser) {
		return userRepository
				.findByProviderAndProviderUserIdAndDeletedAtIsNull(newUser.provider(), newUser.providerUserId())
				.orElseGet(() -> create(newUser));
	}

	// 같은 사람의 다른 요청이 먼저 만들었으면 아무것도 넣지 않고 그 행을 읽는다
	private User create(NewUser newUser) {
		userRepository.insertIfAbsent(newUser.role().name(), newUser.status().name(), newUser.realName(),
				newUser.provider().name(), newUser.providerUserId(), newUser.approvedAt(),
				OffsetDateTime.now(clock).truncatedTo(ChronoUnit.MICROS));
		return userRepository
				.findByProviderAndProviderUserIdAndDeletedAtIsNull(newUser.provider(), newUser.providerUserId())
				// 있던 행이 그사이 지워진 경우다
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
	}

}
