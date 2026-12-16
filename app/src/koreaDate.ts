const DAY_MS = 24 * 60 * 60 * 1000;
const KOREA_OFFSET_MS = 9 * 60 * 60 * 1000;

/** 한국 시간 오늘 "YYYY-MM-DD". 휴대폰 시간대와 상관없다. 서버가 최종 판단한다. */
export function koreaToday(): string {
  // 한국은 서머타임이 없어 늘 UTC+9다
  return new Date(Date.now() + KOREA_OFFSET_MS).toISOString().slice(0, 10);
}

/** "YYYY-MM-DD"에 days일을 더한다. UTC로만 계산해 휴대폰 시간대 영향이 없다. */
export function addDays(date: string, days: number): string {
  return new Date(Date.parse(`${date}T00:00:00Z`) + days * DAY_MS).toISOString().slice(0, 10);
}
