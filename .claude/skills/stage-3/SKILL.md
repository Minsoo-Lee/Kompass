---
name: stage-3
description: kompass 개발 3단계(계획). 계획 작성, 승인, 반려, 재제출, 중단과 홈 화면
disable-model-invocation: true
---

# 3단계: 계획

## 먼저 읽을 것

- `docs/api-spec.md` 0장(계획 단계, 공통 응답 모양), 5장, 6장
- `docs/db-design.md`의 plans, plan_tasks, plan_rejections와 "계획 단계는 어떻게 아나"
- `docs/prd.md` F7~F12, 2장 계획의 진행 단계, 4장 기간 계산

## 이전 단계에서 미룬 것 (이 단계에서 함께 처리)

- 할 일 목록 안의 칸에서 검증 오류가 나면 `fieldErrors[].field`를 어떻게 적을지 정한다 (예: `tasks[0].title`). 정하기 전에 민수에게 묻는다 (`changes/stage-1.md`)

## 기능 (순서대로, 기능 하나 끝날 때마다 테스트, 검수, 보고 뒤 멈추고 민수가 확인하면 커밋한다)

### 3-1. 계획 작성과 계획 단계 계산

- `POST /api/plans`. 계획은 한 번에 하나 (409 `PLAN_ALREADY_EXISTS`)
- phase 계산을 plan 패키지 한 곳에 만든다. `Clock`의 오늘 기준
- Plan 응답 모양(totalDays, dayNumber, recordedDays 등)을 만드는 곳도 한 곳으로
- 테스트: 고정 Clock으로 phase 8가지가 모두 맞게 나오는지

### 3-2. 계획 조회

- `GET /api/plans/current`, `GET /api/plans`, `GET /api/plans/{planId}`
- 남의 계획은 404 `NOT_FOUND`, 코치는 볼 수 있다

### 3-3. 코치의 계획 승인

- `GET /api/coach/plans/pending`, `POST /api/coach/plans/{planId}/approve`
- 시작일 = 승인한 날 + 1일, 종료일 = 시작일 + 7 × 주 − 1일
- 테스트: 11월 25일 승인, 4주 → 11월 26일 ~ 12월 23일

### 3-4. 반려와 재제출

- `POST /api/coach/plans/{planId}/reject`, `PUT /api/plans/{planId}`
- 재제출 때 기존 할 일은 소프트 삭제하고 새로 저장. 반려 이력은 남긴다

### 3-5. 중단

- `POST /api/plans/{planId}/stop`. 진행 중일 때만

### 3-6. 앱: 피코칭자 홈과 계획 작성

- 홈: `GET /api/plans/current`의 phase에 따라 카드 9가지 (`docs/api-spec.md` 5장 홈 카드 표)
- 계획 작성과 고치기 화면 (반려 사유 보이기), 중단(한 번 더 확인)

### 3-7. 앱: 코치의 계획 승인 화면

- 승인 대기 계획 목록, 승인, 반려(사유 입력)

## 이 단계에서 하지 않는 것

- 알림(N3, N4)은 6단계에서 붙인다

## 마지막 기능(3-7)이 끝나면

"3단계 완료"와 함께 확인 시나리오: coachee1이 계획 제출 → coach가 반려 → coachee1이 고쳐서 재제출 → coach가 승인 → coachee1 홈이 "내일 시작"인지 확인
