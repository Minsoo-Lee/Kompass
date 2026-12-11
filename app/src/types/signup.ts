import type { User } from './user';

/** API 명세 4장 GET /api/coach/signups의 항목. */
export type Signup = {
  userId: number;
  realName: string;
  provider: User['provider'];
  /** 가입한 시각 (예: "2026-11-25T21:30:00+09:00") */
  requestedAt: string;
};
