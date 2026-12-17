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

/** "2026-11-26"을 "11월 26일"로, null이면 빈 글자. 글자에서 그대로 읽어 휴대폰 시간대와 상관없게 한다. */
export function formatDate(date: string | null): string {
  const m = date === null ? null : /^\d{4}-(\d{2})-(\d{2})/.exec(date);
  return m ? `${Number(m[1])}월 ${Number(m[2])}일` : '';
}
