package com.kompass.review.service;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.kompass.global.error.BusinessException;
import com.kompass.global.error.ErrorCode;
import com.kompass.plan.domain.Plan;
import com.kompass.plan.domain.PlanPhase;
import com.kompass.plan.dto.PlanResponse;
import com.kompass.plan.repository.PlanRepository;
import com.kompass.plan.service.PlanResponseAssembler;
import com.kompass.review.domain.Cheer;
import com.kompass.review.domain.Review;
import com.kompass.review.dto.WriteCheerRequest;
import com.kompass.review.dto.WriteReviewRequest;
import com.kompass.review.repository.CheerRepository;
import com.kompass.review.repository.ReviewRepository;

/** 피코칭자의 복기 쓰기와 코치의 응원글 쓰기. */
@Service
public class ReviewService {

	private final PlanRepository planRepository;

	private final ReviewRepository reviewRepository;

	private final CheerRepository cheerRepository;

	private final PlanResponseAssembler assembler;

	private final Clock clock;

	ReviewService(PlanRepository planRepository, ReviewRepository reviewRepository,
			CheerRepository cheerRepository, PlanResponseAssembler assembler, Clock clock) {
		this.planRepository = planRepository;
		this.reviewRepository = reviewRepository;
		this.cheerRepository = cheerRepository;
		this.assembler = assembler;
		this.clock = clock;
	}

	/** 기간이 끝난 내 계획에 복기를 한 번 쓴다. 계획은 응원 대기(REVIEWED)가 된다. */
	// TODO(6단계): 커밋 뒤 코치에게 N4(복기 제출)를 보낸다
	@Transactional
	public PlanResponse write(Long userId, Long planId, WriteReviewRequest request) {
		// 계획 행을 잡아 동시 제출이 차례로 돌게 한다. 뒤의 것은 REVIEWED를 보고 409가 된다
		Plan plan = planRepository.lockById(planId)
				.filter(found -> found.getUserId().equals(userId))
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
		if (plan.phase(LocalDate.now(clock)) != PlanPhase.REVIEW_PENDING) {
			throw new BusinessException(ErrorCode.REVIEW_NOT_AVAILABLE);
		}
		reviewRepository.save(new Review(planId, request.content()));
		plan.review();
		return assembler.assemble(plan);
	}

	/** 응원 대기 계획의 복기에 코치가 응원글을 한 번 쓴다. 계획은 완료(COMPLETED)된다. */
	// TODO(6단계): 커밋 뒤 피코칭자에게 N3(응원글 도착)를 보낸다
	@Transactional
	public PlanResponse cheer(Long planId, WriteCheerRequest request) {
		// 계획 행을 잡아 동시 제출이 차례로 돌게 한다. 뒤의 것은 COMPLETED를 보고 409가 된다
		Plan plan = planRepository.lockById(planId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
		if (plan.phase(LocalDate.now(clock)) != PlanPhase.CHEER_PENDING) {
			throw new BusinessException(ErrorCode.CHEER_NOT_AVAILABLE);
		}
		Review review = reviewRepository.findByPlanIdAndDeletedAtIsNull(planId)
				.orElseThrow(() -> new BusinessException(ErrorCode.CHEER_NOT_AVAILABLE));
		cheerRepository.save(new Cheer(review.getId(), request.content()));
		plan.complete();
		return assembler.assemble(plan);
	}

}
