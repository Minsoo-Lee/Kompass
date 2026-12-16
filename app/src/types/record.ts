/** API 명세 0장의 Record의 scores 한 칸. */
export type Score = {
  taskId: number;
  /** 0~10 정수 */
  score: number;
};

/** API 명세 0장의 Record (하루 기록). date는 "2026-12-16", updatedAt은 "2026-12-16T21:00:00+09:00" 모양의 글자다. */
export type DailyRecord = {
  date: string;
  /** 할 일 position 순 */
  scores: Score[];
  comment: string;
  updatedAt: string;
};

/** API 명세 7장 PUT /api/plans/{planId}/records/{date}의 본문. */
export type RecordRequest = {
  scores: Score[];
  comment: string;
};
