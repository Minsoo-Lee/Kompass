import type { User } from '@/types/user';

import { request } from './client';
import { clearTokens } from './tokens';

/** 내 정보 (API 명세 3장). */
export function getMe(): Promise<User> {
  return request<User>('/api/users/me');
}

/** 실명 입력 (API 명세 3장). 앞뒤 공백을 지운 값을 보낸다. */
export function setName(realName: string): Promise<User> {
  return request<User>('/api/users/me/name', { method: 'PUT', body: { realName } });
}

/** 탈퇴 (API 명세 2장). 성공하면 휴대폰의 토큰도 지운다. */
export async function deleteMe(): Promise<void> {
  await request<void>('/api/users/me', { method: 'DELETE' });
  await clearTokens();
}
