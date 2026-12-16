/** API 명세 0장 "계획 단계 (phase)". 서버가 status와 날짜로 계산한다. */
export type Phase =
  | 'PENDING'
  | 'REJECTED'
  | 'APPROVED'
  | 'IN_PROGRESS'
  | 'REVIEW_PENDING'
  | 'CHEER_PENDING'
  | 'COMPLETED'
  | 'STOPPED';

/** API 명세 0장의 Task. */
export type Task = {
  id: number;
  /** 1~3 */
  position: number;
  title: string;
};

/** API 명세 0장의 Rejection. */
export type Rejection = {
  reason: string;
  createdAt: string;
};

/** API 명세 0장의 Content (복기, 응원글). */
export type Content = {
  content: string;
  createdAt: string;
};

/** API 명세 0장의 Plan. date는 "2026-11-26", datetime은 "2026-11-25T19:00:00+09:00" 모양의 글자다. */
export type Plan = {
  id: number;
  goal: string;
  durationWeeks: number;
  totalDays: number;
  phase: Phase;
  startDate: string | null;
  endDate: string | null;
  dayNumber: number | null;
  recordedDays: number;
  /** position 순 */
  tasks: Task[];
  /** 최근 것이 먼저 */
  rejections: Rejection[];
  review: Content | null;
  cheer: Content | null;
  approvedAt: string | null;
  stoppedAt: string | null;
  createdAt: string;
};

/** API 명세 0장의 PlanSummary (지난 계획 요약). */
export type PlanSummary = {
  id: number;
  goal: string;
  durationWeeks: number;
  phase: 'COMPLETED' | 'STOPPED';
  startDate: string;
  endDate: string;
  recordedDays: number;
};

/** API 명세 5장 GET /api/plans/current의 응답. */
export type CurrentPlanResponse = {
  plan: Plan | null;
  todayRecorded: boolean;
  yesterdayRecorded: boolean;
};

/** API 명세 5장 POST /api/plans, PUT /api/plans/{planId}의 본문. */
export type PlanRequest = {
  goal: string;
  durationWeeks: number;
  tasks: string[];
};

/** API 명세 6장 GET /api/coach/plans/pending의 항목. */
export type PendingPlan = {
  planId: number;
  userId: number;
  realName: string;
  goal: string;
  durationWeeks: number;
  /** position 순 */
  tasks: Task[];
  submittedAt: string;
  resubmitted: boolean;
};
