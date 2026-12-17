import type { CurrentPlanResponse, PendingPlan, Plan, PlanRequest, PlanSummary } from '@/types/plan';

import { request } from './client';

/** 지금 계획 하나와 오늘 기록 여부. 홈 카드를 고를 때 쓴다 (API 명세 5장). */
export function getCurrentPlan(): Promise<CurrentPlanResponse> {
  return request<CurrentPlanResponse>('/api/plans/current');
}

/** 계획 작성. 승인 대기 계획이 된다 (API 명세 5장). */
export function createPlan(body: PlanRequest): Promise<Plan> {
  return request<Plan>('/api/plans', { method: 'POST', body });
}

/** 반려된 계획을 고쳐서 다시 제출 (API 명세 5장). */
export function resubmitPlan(planId: number, body: PlanRequest): Promise<Plan> {
  return request<Plan>(`/api/plans/${planId}`, { method: 'PUT', body });
}

/** 진행 중인 계획 중단 (API 명세 5장). */
export function stopPlan(planId: number): Promise<Plan> {
  return request<Plan>(`/api/plans/${planId}/stop`, { method: 'POST' });
}

/** 승인을 기다리는 계획 목록. 오래 기다린 순 (API 명세 6장). */
export function getPendingPlans(): Promise<PendingPlan[]> {
  return request<PendingPlan[]>('/api/coach/plans/pending');
}

/** 코치의 계획 승인 (API 명세 6장). */
export function approvePlan(planId: number): Promise<Plan> {
  return request<Plan>(`/api/coach/plans/${planId}/approve`, { method: 'POST' });
}

/** 코치의 계획 반려. 사유 1~300자 (API 명세 6장). */
export function rejectPlan(planId: number, reason: string): Promise<Plan> {
  return request<Plan>(`/api/coach/plans/${planId}/reject`, { method: 'POST', body: { reason } });
}

/** 복기 쓰기. 기간이 끝난 다음 날부터 한 번 낼 수 있다 (API 명세 8장, F17). */
export function submitReview(planId: number, content: string): Promise<Plan> {
  return request<Plan>(`/api/plans/${planId}/review`, { method: 'POST', body: { content } });
}

/** 지난 계획 목록. 끝났거나 중단한 내 계획, 최근 순 (API 명세 5장, F16). */
export function getPastPlans(): Promise<PlanSummary[]> {
  return request<PlanSummary[]>('/api/plans');
}

/** 계획 상세. 복기와 응원글이 함께 온다 (API 명세 5장, F16, F19). */
export function getPlan(planId: number): Promise<Plan> {
  return request<Plan>(`/api/plans/${planId}`);
}

/** 코치의 응원글 쓰기. 응원 대기 계획에 한 번 쓰고, 쓰면 계획이 완료된다 (API 명세 8장, F18). */
export function writeCheer(planId: number, content: string): Promise<Plan> {
  return request<Plan>(`/api/coach/plans/${planId}/cheer`, { method: 'POST', body: { content } });
}
