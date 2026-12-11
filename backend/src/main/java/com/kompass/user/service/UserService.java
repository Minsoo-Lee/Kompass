package com.kompass.user.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.kompass.global.error.BusinessException;
import com.kompass.global.error.ErrorCode;
import com.kompass.user.domain.User;
import com.kompass.user.domain.UserRole;
import com.kompass.user.dto.UserResponse;
import com.kompass.user.repository.UserRepository;

/** 내 정보 조회, 실명 입력, 탈퇴. */
@Service
public class UserService {

	private final UserRepository userRepository;

	private final Clock clock;

	UserService(UserRepository userRepository, Clock clock) {
		this.userRepository = userRepository;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public UserResponse getMe(Long userId) {
		return UserResponse.from(find(userId));
	}

	/** 실명을 저장하고 가입 승인 대기로 바꾼다. 실명 입력 전일 때만 된다. */
	// TODO(6단계): 커밋 뒤 코치에게 N4(새 가입 요청)를 보낸다
	@Transactional
	public UserResponse setName(Long userId, String realName) {
		// 조건부 UPDATE라 동시에 두 번 와도 한 번만 바뀐다
		int updated = userRepository.setNameIfRequired(userId, realName,
				OffsetDateTime.now(clock).truncatedTo(ChronoUnit.MICROS));
		User user = find(userId);
		if (updated == 0) {
			throw new BusinessException(ErrorCode.NAME_ALREADY_SET);
		}
		return UserResponse.from(user);
	}

	/** 탈퇴. 사용자 행을 실제로 지워 계획, 기록, 토큰 같은 딸린 행도 CASCADE로 지운다. */
	// TODO(8단계): Apple 사용자면 지우기 전에 Apple 토큰을 철회한다. 철회가 실패해도 지운다
	@Transactional
	public void withdraw(Long userId) {
		// 조건부 DELETE라 동시에 두 번 와도 한 번만 지운다. 나중 요청은 지운 사용자라 401이다
		if (userRepository.deleteIfActiveCoachee(userId) == 0) {
			User user = find(userId);
			// 승인 전 피코칭자는 보안 설정이 먼저 막는다
			throw new BusinessException(user.getRole() == UserRole.COACH
					? ErrorCode.COACH_CANNOT_WITHDRAW
					: ErrorCode.SIGNUP_NOT_APPROVED);
		}
	}

	// 토큰 확인 뒤 사용자가 지워졌으면 지운 사용자의 토큰과 같이 401이다
	private User find(Long userId) {
		return userRepository.findByIdAndDeletedAtIsNull(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
	}

}
