package com.kompass.plan.service;

import java.util.List;
import java.util.stream.IntStream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.kompass.global.error.BusinessException;
import com.kompass.global.error.ErrorCode;
import com.kompass.plan.domain.Plan;
import com.kompass.plan.domain.PlanStatus;
import com.kompass.plan.domain.PlanTask;
import com.kompass.global.security.LoginUser;
import com.kompass.plan.dto.CreatePlanRequest;
import com.kompass.plan.dto.CurrentPlanResponse;
import com.kompass.plan.dto.PlanResponse;
import com.kompass.plan.dto.PlanSummaryResponse;
import com.kompass.plan.repository.PlanRepository;
import com.kompass.plan.repository.PlanTaskRepository;
import com.kompass.user.domain.UserRole;
import com.kompass.user.repository.UserRepository;

/** 피코칭자의 계획 작성과 조회. */
@Service
public class PlanService {

	private final UserRepository userRepository;

	private final PlanRepository planRepository;

	private final PlanTaskRepository planTaskRepository;

	private final PlanResponseAssembler assembler;

	PlanService(UserRepository userRepository, PlanRepository planRepository, PlanTaskRepository planTaskRepository,
			PlanResponseAssembler assembler) {
		this.userRepository = userRepository;
		this.planRepository = planRepository;
		this.planTaskRepository = planTaskRepository;
		this.assembler = assembler;
	}

	/** 승인 대기 계획을 만든다. 끝나지 않은 계획이 있으면 만들지 않는다. */
	// TODO(6단계): 커밋 뒤 코치에게 N4(계획 제출)를 보낸다
	@Transactional
	public PlanResponse create(Long userId, CreatePlanRequest request) {
		// 사용자 행을 잡아 같은 사람의 동시 제출이 차례로 검사되게 한다. 토큰 확인 뒤 지워졌으면 401이다
		userRepository.lockForPlanWrite(userId).orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
		if (planRepository.existsByUserIdAndStatusInAndDeletedAtIsNull(userId, PlanStatus.UNFINISHED)) {
			throw new BusinessException(ErrorCode.PLAN_ALREADY_EXISTS);
		}
		Plan plan = planRepository.save(new Plan(userId, request.goal(), request.durationWeeks()));
		List<String> titles = request.tasks();
		// 적은 순서가 position이다 (1부터)
		planTaskRepository.saveAll(IntStream.range(0, titles.size())
				.mapToObj(i -> new PlanTask(plan.getId(), i + 1, titles.get(i)))
				.toList());
		return assembler.assemble(plan);
	}

	/** 지우지 않은 내 계획 중 가장 최근 것. 없으면 plan은 null이다. */
	@Transactional(readOnly = true)
	public CurrentPlanResponse current(Long userId) {
		PlanResponse plan = planRepository.findFirstByUserIdAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(userId)
				.map(assembler::assemble)
				.orElse(null);
		// TODO(4단계): 진행 중이면 오늘 기록이 있는지 본다. 다른 단계에서는 늘 false다
		return new CurrentPlanResponse(plan, false);
	}

	/** 내 지난 계획(완료, 중단). 최근 것이 먼저다. */
	@Transactional(readOnly = true)
	public List<PlanSummaryResponse> history(Long userId) {
		return planRepository
				.findByUserIdAndStatusInAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(userId, PlanStatus.FINISHED)
				.stream()
				.map(assembler::summarize)
				.toList();
	}

	/** 계획 하나. 코치는 모든 계획을, 피코칭자는 자기 계획만 본다. 남의 계획은 있다는 것도 알리지 않게 404다. */
	@Transactional(readOnly = true)
	public PlanResponse get(LoginUser user, Long planId) {
		return planRepository.findByIdAndDeletedAtIsNull(planId)
				.filter(plan -> user.role() == UserRole.COACH || plan.getUserId().equals(user.id()))
				.map(assembler::assemble)
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
	}

}
