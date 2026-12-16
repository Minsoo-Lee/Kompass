import type { CoacheeDetail, CoacheeListItem } from '@/types/coachee';

import { request } from './client';

/** 코치의 피코칭자 목록. 코치가 할 일이 있는 사람이 먼저다. 순서는 서버가 정한다 (API 명세 9장). */
export function getCoachees(): Promise<CoacheeListItem[]> {
  return request<CoacheeListItem[]>('/api/coach/coachees');
}

/** 코치의 피코칭자 상세 (API 명세 9장). */
export function getCoachee(userId: number): Promise<CoacheeDetail> {
  return request<CoacheeDetail>(`/api/coach/coachees/${userId}`);
}
