package com.kompass.plan.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.kompass.global.error.BusinessException;
import com.kompass.global.error.ErrorCode;
import com.kompass.plan.domain.Plan;
import com.kompass.plan.domain.PlanPhase;
import com.kompass.plan.domain.PlanRejection;
import com.kompass.plan.domain.PlanStatus;
import com.kompass.plan.domain.PlanTask;
import com.kompass.global.security.LoginUser;
import com.kompass.plan.dto.CreatePlanRequest;
import com.kompass.plan.dto.CurrentPlanResponse;
import com.kompass.plan.dto.PendingPlanResponse;
import com.kompass.plan.dto.PlanResponse;
import com.kompass.plan.dto.PlanSummaryResponse;
import com.kompass.plan.dto.RejectPlanRequest;
import com.kompass.plan.repository.PlanRejectionRepository;
import com.kompass.plan.repository.PlanRepository;
import com.kompass.plan.repository.PlanTaskRepository;
import com.kompass.record.repository.DailyRecordRepository;
import com.kompass.user.domain.User;
import com.kompass.user.domain.UserRole;
import com.kompass.user.repository.UserRepository;

/** 피코칭자의 계획 작성, 조회, 재제출, 중단과 코치의 계획 승인, 반려. */
@Service
public class PlanService {

	private final UserRepository userRepository;

	private final PlanRepository planRepository;

	private final PlanTaskRepository planTaskRepository;

	private final PlanRejectionRepository planRejectionRepository;

	private final DailyRecordRepository dailyRecordRepository;

	private final PlanResponseAssembler assembler;

	private final Clock clock;

	PlanService(UserRepository userRepository, PlanRepository planRepository, PlanTaskRepository planTaskRepository,
			PlanRejectionRepository planRejectionRepository, DailyRecordRepository dailyRecordRepository,
			PlanResponseAssembler assembler, Clock clock) {
		this.dailyRecordRepository = dailyRecordRepository;
		this.planRejectionRepository = planRejectionRepository;
		this.userRepository = userRepository;
		this.planRepository = planRepository;
		this.planTaskRepository = planTaskRepository;
		this.assembler = assembler;
		this.clock = clock;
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
		Plan plan = planRepository.save(new Plan(userId, request.goal(), request.durationWeeks(),
				OffsetDateTime.now(clock).truncatedTo(ChronoUnit.MICROS)));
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
		// 진행 중일 때만 오늘 기록이 있는지 본다. 다른 단계에서는 늘 false다
		boolean todayRecorded = plan != null && plan.phase() == PlanPhase.IN_PROGRESS
				&& dailyRecordRepository.existsByPlanIdAndRecordDateAndDeletedAtIsNull(plan.id(), LocalDate.now(clock));
		// 단계는 보지 않는다. 어제가 기간 밖이면 기록이 없어 false다
		boolean yesterdayRecorded = plan != null && dailyRecordRepository
				.existsByPlanIdAndRecordDateAndDeletedAtIsNull(plan.id(), LocalDate.now(clock).minusDays(1));
		return new CurrentPlanResponse(plan, todayRecorded, yesterdayRecorded);
	}

	/** 내 지난 계획(완료, 중단). 최근 것이 먼저다. */
	@Transactional(readOnly = true)
	public List<PlanSummaryResponse> history(Long userId) {
		return assembler.summarize(planRepository
				.findByUserIdAndStatusInAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(userId, PlanStatus.FINISHED));
	}

	/** 계획 하나. 코치는 모든 계획을, 피코칭자는 자기 계획만 본다. 남의 계획은 있다는 것도 알리지 않게 404다. */
	@Transactional(readOnly = true)
	public PlanResponse get(LoginUser user, Long planId) {
		return assembler.assemble(findReadable(user, planId));
	}

	/** 본인 또는 코치가 볼 수 있는 계획. 다른 피코칭자의 계획이나 없는 계획은 404다. */
	@Transactional(readOnly = true)
	public Plan findReadable(LoginUser user, Long planId) {
		return planRepository.findByIdAndDeletedAtIsNull(planId)
				.filter(plan -> user.role() == UserRole.COACH || plan.getUserId().equals(user.id()))
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
	}

	/** 코치의 승인 대기 목록. 오래 기다린(마지막 제출이 이른) 순이다. 계획 수와 상관없이 쿼리 네 번이다. */
	@Transactional(readOnly = true)
	public List<PendingPlanResponse> pending() {
		List<Plan> plans = planRepository.findByStatusAndDeletedAtIsNullOrderBySubmittedAtAscIdAsc(PlanStatus.PENDING);
		if (plans.isEmpty()) {
			return List.of();
		}
		List<Long> planIds = plans.stream().map(Plan::getId).toList();
		Map<Long, List<PlanResponse.Task>> tasks = planTaskRepository
				.findByPlanIdInAndDeletedAtIsNullOrderByPositionAsc(planIds).stream()
				.collect(Collectors.groupingBy(PlanTask::getPlanId, Collectors.mapping(
						task -> new PlanResponse.Task(task.getId(), task.getPosition(), task.getTitle()),
						Collectors.toList())));
		Set<Long> rejected = planRejectionRepository.findRejectedPlanIds(planIds);
		Map<Long, User> users = userRepository.findAllById(plans.stream().map(Plan::getUserId).distinct().toList())
				.stream().collect(Collectors.toMap(User::getId, Function.identity()));
		return plans.stream()
				// 두 읽기 사이에 탈퇴나 가입 거절로 사용자 행이 지워진 계획은 뺀다
				.filter(plan -> users.containsKey(plan.getUserId()))
				.map(plan -> new PendingPlanResponse(plan.getId(), plan.getUserId(),
						users.get(plan.getUserId()).getRealName(), plan.getGoal(), plan.getDurationWeeks(),
						tasks.getOrDefault(plan.getId(), List.of()), plan.getSubmittedAt(),
						rejected.contains(plan.getId())))
				.toList();
	}

	/** 코치가 승인 대기 계획을 승인한다. 다음 날 시작한다. */
	// TODO(6단계): 커밋 뒤 피코칭자에게 N3(계획 승인)를 보낸다
	@Transactional
	public PlanResponse approve(Long planId) {
		// 계획 행을 잡아 같은 계획의 승인, 반려, 재제출이 겹치면 앞의 것이 끝난 상태를 보고 판단한다
		Plan plan = planRepository.lockById(planId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
		if (plan.getStatus() != PlanStatus.PENDING) {
			throw new BusinessException(ErrorCode.PLAN_NOT_PENDING);
		}
		plan.approve(OffsetDateTime.now(clock).truncatedTo(ChronoUnit.MICROS));
		return assembler.assemble(plan);
	}

	/** 코치가 승인 대기 계획을 반려한다. 사유는 반려 이력으로 쌓인다. */
	// TODO(6단계): 커밋 뒤 피코칭자에게 N3(계획 반려)를 보낸다
	@Transactional
	public PlanResponse reject(Long planId, RejectPlanRequest request) {
		Plan plan = planRepository.lockById(planId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
		if (plan.getStatus() != PlanStatus.PENDING) {
			throw new BusinessException(ErrorCode.PLAN_NOT_PENDING);
		}
		plan.reject();
		planRejectionRepository.save(new PlanRejection(planId, request.reason()));
		return assembler.assemble(plan);
	}

	/** 반려된 내 계획을 고쳐 다시 낸다. 할 일은 예전 것을 지우고 새로 저장한다. 반려 이력은 그대로 둔다. */
	// TODO(6단계): 커밋 뒤 코치에게 N4(계획 재제출)를 보낸다
	@Transactional
	public PlanResponse resubmit(Long userId, Long planId, CreatePlanRequest request) {
		Plan plan = planRepository.lockById(planId)
				.filter(found -> found.getUserId().equals(userId))
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
		if (plan.getStatus() != PlanStatus.REJECTED) {
			throw new BusinessException(ErrorCode.PLAN_NOT_REJECTED);
		}
		OffsetDateTime now = OffsetDateTime.now(clock).truncatedTo(ChronoUnit.MICROS);
		plan.resubmit(request.goal(), request.durationWeeks(), now);
		planTaskRepository.findByPlanIdAndDeletedAtIsNullOrderByPositionAsc(planId)
				.forEach(task -> task.softDelete(now));
		// 새 할 일은 저장하자마자 INSERT된다(IDENTITY). 지운 표시를 먼저 내보내야 (plan_id, position) 부분 UNIQUE에 걸리지 않는다
		planTaskRepository.flush();
		List<String> titles = request.tasks();
		planTaskRepository.saveAll(IntStream.range(0, titles.size())
				.mapToObj(i -> new PlanTask(planId, i + 1, titles.get(i)))
				.toList());
		return assembler.assemble(plan);
	}

	/** 피코칭자가 진행 중인 자기 계획을 중단한다. 승인됨(내일 시작)이나 복기 대기는 중단할 수 없다. */
	@Transactional
	public PlanResponse stop(Long userId, Long planId) {
		Plan plan = planRepository.lockById(planId)
				.filter(found -> found.getUserId().equals(userId))
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
		OffsetDateTime now = OffsetDateTime.now(clock).truncatedTo(ChronoUnit.MICROS);
		if (plan.phase(now.toLocalDate()) != PlanPhase.IN_PROGRESS) {
			throw new BusinessException(ErrorCode.PLAN_NOT_STOPPABLE);
		}
		plan.stop(now);
		return assembler.assemble(plan);
	}

}
