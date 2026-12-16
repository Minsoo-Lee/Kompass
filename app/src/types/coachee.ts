import type { Phase, Plan, PlanSummary } from './plan';
import type { User } from './user';

/** API 명세 9장의 뱃지. */
export type Badge = 'SIGNUP_PENDING' | 'PLAN_PENDING' | 'CHEER_PENDING' | 'IN_PROGRESS' | 'NO_PLAN';

/** API 명세 9장 GET /api/coach/coachees의 항목. */
export type CoacheeListItem = {
  userId: number;
  realName: string;
  badge: Badge;
  /** 가장 최근 계획의 요약. 계획이 없으면 null */
  currentPlan: {
    id: number;
    goal: string;
    phase: Phase;
    durationWeeks: number;
    /** 진행 중일 때 몇째 날 */
    dayNumber: number | null;
    totalDays: number;
  } | null;
};


/** API 명세 9장 GET /api/coach/coachees/{userId}의 응답. */
export type CoacheeDetail = {
  user: User;
  /** 가장 최근 계획 (COMPLETED, STOPPED가 아닌 것). 없으면 null */
  currentPlan: Plan | null;
  /** 지난 계획, 최근 순 */
  pastPlans: PlanSummary[];
};
