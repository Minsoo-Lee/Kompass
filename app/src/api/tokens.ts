import * as SecureStore from 'expo-secure-store';

import type { TokenPair } from '@/types/user';

// 토큰은 휴대폰의 안전한 저장소(expo-secure-store)에만 둔다
const ACCESS_KEY = 'accessToken';
const REFRESH_KEY = 'refreshToken';

export async function loadTokens(): Promise<TokenPair | null> {
  const [accessToken, refreshToken] = await Promise.all([
    SecureStore.getItemAsync(ACCESS_KEY),
    SecureStore.getItemAsync(REFRESH_KEY),
  ]);
  return accessToken && refreshToken ? { accessToken, refreshToken } : null;
}

export async function saveTokens({ accessToken, refreshToken }: TokenPair): Promise<void> {
  // 리프레시를 먼저 둔다: 두 번째 저장만 실패해도 새 리프레시 토큰이 남아 다음 갱신이 된다 (서버는 옛 것을 지운다)
  await SecureStore.setItemAsync(REFRESH_KEY, refreshToken);
  await SecureStore.setItemAsync(ACCESS_KEY, accessToken);
}

export async function clearTokens(): Promise<void> {
  await Promise.all([SecureStore.deleteItemAsync(ACCESS_KEY), SecureStore.deleteItemAsync(REFRESH_KEY)]);
}
