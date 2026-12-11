import type { LoginResponse, User } from '@/types/user';

import { request } from './client';
import { clearTokens, loadTokens, saveTokens } from './tokens';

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

/**
 * 로그아웃 (API 명세 2장). 서버 응답이 실패해도 휴대폰의 토큰은 지운다.
 * 알림 토큰(expoPushToken)은 6단계에서 더한다.
 */
export async function logout(): Promise<void> {
  try {
    await request<void>('/api/auth/logout', {
      method: 'POST',
      // 갱신으로 리프레시 토큰이 바뀌어도 그 순간 저장된 것을 보낸다
      makeBody: async () => ({ refreshToken: (await loadTokens())?.refreshToken }),
    });
  } finally {
    await clearTokens();
  }
}
