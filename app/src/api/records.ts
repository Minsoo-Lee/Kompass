import type { DailyRecord, RecordRequest } from '@/types/record';

import { request } from './client';

/** 그날 기록 저장. 같은 날짜로 다시 보내면 덮어쓴다 (API 명세 7장). date는 "2026-12-16" 모양. */
export function saveRecord(planId: number, date: string, body: RecordRequest): Promise<DailyRecord> {
  return request<DailyRecord>(`/api/plans/${planId}/records/${date}`, { method: 'PUT', body });
}

/** 계획 하나의 기록. 기록이 있는 날만 날짜순 (API 명세 7장). */
export function getRecords(planId: number): Promise<DailyRecord[]> {
  return request<DailyRecord[]>(`/api/plans/${planId}/records`);
}
