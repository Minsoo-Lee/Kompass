import type { User } from '@/types/user';

import { request } from './client';

/** 내 정보 (API 명세 3장). */
export function getMe(): Promise<User> {
  return request<User>('/api/users/me');
}

/** 실명 입력 (API 명세 3장). 앞뒤 공백을 지운 값을 보낸다. */
export function setName(realName: string): Promise<User> {
  return request<User>('/api/users/me/name', { method: 'PUT', body: { realName } });
}
