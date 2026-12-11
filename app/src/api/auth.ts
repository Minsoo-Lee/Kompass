import type { LoginResponse, User } from '@/types/user';

import { request } from './client';
import { saveTokens } from './tokens';

/** 테스트 계정 (API 명세 14장). 서버의 local 프로필에만 있다. */
export const DEV_ACCOUNTS = ['coach', 'coachee1', 'coachee2', 'newbie'] as const;
export type DevAccount = (typeof DEV_ACCOUNTS)[number];

/** 테스트 로그인. 토큰을 저장하고 사용자를 준다. */
export async function devLogin(account: DevAccount): Promise<User> {
  const { accessToken, refreshToken, user } = await request<LoginResponse>('/api/dev/login', {
    method: 'POST',
    body: { account },
    auth: false,
  });
  await saveTokens({ accessToken, refreshToken });
  return user;
}

