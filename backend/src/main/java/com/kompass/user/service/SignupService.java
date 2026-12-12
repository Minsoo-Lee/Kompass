package com.kompass.user.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.kompass.global.error.BusinessException;
import com.kompass.global.error.ErrorCode;
import com.kompass.user.domain.UserStatus;
import com.kompass.user.dto.SignupResponse;
import com.kompass.user.dto.UserResponse;
import com.kompass.user.repository.UserRepository;

/** 코치의 가입 승인과 거절. */
// 조건부 UPDATE와 DELETE라 승인과 거절이 동시에 와도 하나만 된다
@Service
public class SignupService {

	private final UserRepository userRepository;

	private final Clock clock;

	SignupService(UserRepository userRepository, Clock clock) {
		this.userRepository = userRepository;
		this.clock = clock;
	}

	/** 가입 승인 대기인 사람을 실명을 먼저 낸 순으로. */
	@Transactional(readOnly = true)
	public List<SignupResponse> list() {
		return userRepository.findByStatusAndDeletedAtIsNullOrderByNameCreatedAtAscIdAsc(UserStatus.PENDING).stream()
				.map(SignupResponse::from)
				.toList();
	}

	// TODO(6단계): 커밋 뒤 그 피코칭자에게 N3(가입 승인)를 보낸다
	@Transactional
	public UserResponse approve(Long userId) {
		int updated = userRepository.approveIfPending(userId,
				OffsetDateTime.now(clock).truncatedTo(ChronoUnit.MICROS));
		if (updated == 0) {
			throw notPending(userId);
		}
		// 방금 바꾼 행을 이 트랜잭션이 잡고 있어 사라지지 않는다
		return UserResponse.from(userRepository.findByIdAndDeletedAtIsNull(userId).orElseThrow());
	}

	/** 사용자 행을 실제로 지운다. 기기 토큰도 함께 지워지므로 거절 알림은 보내지 않는다. */
	// TODO(8단계): Apple 사용자면 지우기 전에 Apple 토큰을 철회한다
	@Transactional
	public void reject(Long userId) {
		if (userRepository.deleteIfPending(userId) == 0) {
			throw notPending(userId);
		}
	}

	private BusinessException notPending(Long userId) {
		return new BusinessException(userRepository.findByIdAndDeletedAtIsNull(userId).isPresent()
				? ErrorCode.NOT_PENDING_SIGNUP
				: ErrorCode.NOT_FOUND);
	}

}
