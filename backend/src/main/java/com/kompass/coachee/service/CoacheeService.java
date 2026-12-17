package com.kompass.coachee.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.kompass.coachee.dto.CoacheeBadge;
import com.kompass.coachee.dto.CoacheeDetailResponse;
import com.kompass.coachee.dto.CoacheeResponse;
import com.kompass.global.error.BusinessException;
import com.kompass.global.error.ErrorCode;
import com.kompass.plan.domain.Plan;
import com.kompass.plan.domain.PlanPhase;
import com.kompass.plan.domain.PlanStatus;
import com.kompass.plan.repository.PlanRepository;
import com.kompass.plan.service.PlanResponseAssembler;
import com.kompass.plan.service.PlanService;
import com.kompass.review.repository.ReviewRepository;
import com.kompass.review.repository.ReviewRepository.ReviewedAt;
import com.kompass.user.domain.User;
import com.kompass.user.domain.UserRole;
import com.kompass.user.domain.UserStatus;
import com.kompass.user.dto.UserResponse;
import com.kompass.user.repository.UserRepository;

/** 코치가 피코칭자를 본다 (F20, F21). */
@Service
public class CoacheeService {

	/** 실명을 입력한 피코칭자. NAME_REQUIRED는 목록과 상세 어디에도 나오지 않는다. */
	private static final List<UserStatus> NAMED = List.of(UserStatus.PENDING, UserStatus.ACTIVE);

	private final UserRepository userRepository;

	private final PlanRepository planRepository;

	private final ReviewRepository reviewRepository;

	private final PlanService planService;

	private final PlanResponseAssembler assembler;

	private final Clock clock;

	CoacheeService(UserRepository userRepository, PlanRepository planRepository,
			ReviewRepository reviewRepository, PlanService planService, PlanResponseAssembler assembler, Clock clock) {
		this.userRepository = userRepository;
		this.planRepository = planRepository;
		this.reviewRepository = reviewRepository;
		this.planService = planService;
		this.assembler = assembler;
		this.clock = clock;
	}

	/**
	 * 피코칭자 목록. 가입 대기, 계획 승인 대기, 응원 대기를 섞어 기다리기 시작한 시각이 이른 순으로 먼저 두고, 그다음 진행 중,
	 * 계획 작성 전을 이름순으로 둔다. 사람 수와 상관없이 쿼리 세 번이다.
	 */
	@Transactional(readOnly = true)
	public List<CoacheeResponse> list() {
		List<User> users = userRepository.findByRoleAndStatusInAndDeletedAtIsNull(UserRole.COACHEE, NAMED);
		if (users.isEmpty()) {
			return List.of();
		}
		Map<Long, Plan> latest = planRepository.findLatestByUserIds(users.stream().map(User::getId).toList()).stream()
				.collect(Collectors.toMap(Plan::getUserId, Function.identity()));
		List<Long> reviewedPlanIds = latest.values().stream()
				.filter(plan -> plan.getStatus() == PlanStatus.REVIEWED).map(Plan::getId).toList();
		Map<Long, Instant> reviewedAt = reviewedPlanIds.isEmpty() ? Map.of()
				: reviewRepository.findReviewedAt(reviewedPlanIds).stream()
						.collect(Collectors.toMap(ReviewedAt::getPlanId, ReviewedAt::getReviewedAt));
		LocalDate today = LocalDate.now(clock);

		return users.stream()
				.map(user -> toRow(user, latest.get(user.getId()), reviewedAt, today))
				.sorted(Comparator.comparingInt((Row row) -> row.response.badge().waitsForCoach() ? 0
						: row.response.badge() == CoacheeBadge.IN_PROGRESS ? 1 : 2)
						// 기다리는 뱃지끼리는 기다린 시각, 나머지는 이름. 둘 중 하나만 쓰이고 다른 하나는 null이다
						.thenComparing((Row row) -> row.waitingSince,
								Comparator.nullsLast(Comparator.naturalOrder()))
						.thenComparing((Row row) -> row.response.badge().waitsForCoach() ? null
								: row.response.realName(), Comparator.nullsLast(CoacheeService::compareNames))
						.thenComparing((Row row) -> row.response.userId()))
				.map(Row::response)
				.toList();
	}

	/** 피코칭자 상세. 없거나 지웠거나 실명 입력 전이거나 코치면 404다. */
	@Transactional(readOnly = true)
	public CoacheeDetailResponse get(Long userId) {
		User user = userRepository.findByIdAndRoleAndStatusInAndDeletedAtIsNull(userId, UserRole.COACHEE, NAMED)
				.orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
		return new CoacheeDetailResponse(UserResponse.from(user),
				planRepository.findFirstByUserIdAndStatusInAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(userId,
						PlanStatus.UNFINISHED).map(assembler::assemble).orElse(null),
				planService.history(userId));
	}

	/** 글자 하나씩 비교한다. 한글, 영문 대문자, 영문 소문자, 그 밖의 글자 순이고 같은 묶음 안은 유니코드 순이다. */
	static int compareNames(String a, String b) {
		int i = 0;
		int j = 0;
		while (i < a.length() && j < b.length()) {
			int x = a.codePointAt(i);
			int y = b.codePointAt(j);
			int diff = x == y ? 0 : nameGroup(x) != nameGroup(y) ? nameGroup(x) - nameGroup(y) : x - y;
			if (diff != 0) {
				return diff;
			}
			i += Character.charCount(x);
			j += Character.charCount(y);
		}
		// 앞 글자가 모두 같으면 짧은 쪽이 앞이다
		return (a.length() - i) - (b.length() - j);
	}

	private static int nameGroup(int c) {
		if (Character.UnicodeScript.of(c) == Character.UnicodeScript.HANGUL) {
			return 0;
		}
		return c >= 'A' && c <= 'Z' ? 1 : c >= 'a' && c <= 'z' ? 2 : 3;
	}

	private record Row(CoacheeResponse response, Instant waitingSince) {
	}

	private static Row toRow(User user, Plan plan, Map<Long, Instant> reviewedAt, LocalDate today) {
		PlanPhase phase = plan == null ? null : plan.phase(today);
		CoacheeBadge badge;
		Instant waitingSince = null;
		if (user.getStatus() == UserStatus.PENDING) {
			badge = CoacheeBadge.SIGNUP_PENDING;
			// name_created_at은 NULL을 허용하는 열이다. 비어 있으면 대기 묶음의 맨 뒤로 간다
			waitingSince = user.getNameCreatedAt() == null ? null : user.getNameCreatedAt().toInstant();
		}
		else if (phase == PlanPhase.PENDING) {
			badge = CoacheeBadge.PLAN_PENDING;
			waitingSince = plan.getSubmittedAt().toInstant();
		}
		else if (phase == PlanPhase.CHEER_PENDING) {
			badge = CoacheeBadge.CHEER_PENDING;
			waitingSince = reviewedAt.get(plan.getId());
		}
		else if (phase == PlanPhase.APPROVED || phase == PlanPhase.IN_PROGRESS || phase == PlanPhase.REVIEW_PENDING) {
			badge = CoacheeBadge.IN_PROGRESS;
		}
		else {
			badge = CoacheeBadge.NO_PLAN;
		}
		CoacheeResponse.CurrentPlan current = plan == null ? null
				: new CoacheeResponse.CurrentPlan(plan.getId(), plan.getGoal(), phase, plan.getDurationWeeks(),
						plan.dayNumber(today), plan.getDurationWeeks() * 7);
		return new Row(new CoacheeResponse(user.getId(), user.getRealName(), badge, current), waitingSince);
	}

}
