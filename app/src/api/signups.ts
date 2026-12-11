import type { Signup } from '@/types/signup';
import type { User } from '@/types/user';

import { request } from './client';

/** 가입 대기 목록, 오래 기다린 순 (API 명세 4장). */
export function getSignups(): Promise<Signup[]> {
  return request<Signup[]>('/api/coach/signups');
}

/** 가입 승인 (API 명세 4장). */
export function approveSignup(userId: number): Promise<User> {
  return request<User>(`/api/coach/signups/${userId}/approve`, { method: 'POST' });
}

/** 가입 거절. 그 사람의 계정을 지운다 (API 명세 4장). */
export function rejectSignup(userId: number): Promise<void> {
  return request<void>(`/api/coach/signups/${userId}/reject`, { method: 'POST' });
}
