import type { User } from '@/types/user';

/** 가입 상태에 맞는 첫 화면 (API 명세 2장). */
export function screenFor(user: User): '/real-name' | '/signup-pending' | '/home' | '/coachees' {
  switch (user.status) {
    case 'NAME_REQUIRED':
      return '/real-name';
    case 'PENDING':
      return '/signup-pending';
    case 'ACTIVE':
      return user.role === 'COACH' ? '/coachees' : '/home';
  }
}
