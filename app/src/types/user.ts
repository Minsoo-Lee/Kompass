/** API 명세 0장의 User. */
export type User = {
  id: number;
  role: 'COACH' | 'COACHEE';
  status: 'NAME_REQUIRED' | 'PENDING' | 'ACTIVE';
  realName: string | null;
  provider: 'KAKAO' | 'GOOGLE' | 'APPLE';
};

/** API 명세 2장 POST /api/auth/refresh의 응답. */
export type TokenPair = {
  accessToken: string;
  refreshToken: string;
};

/** API 명세 2장 POST /api/auth/{provider}와 14장 POST /api/dev/login의 응답. */
export type LoginResponse = TokenPair & {
  user: User;
};
