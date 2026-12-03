---
name: stage-4
description: kompass 개발 4단계(매일 기록). 기록 저장과 조회, 코치의 피코칭자 목록과 상세
disable-model-invocation: true
---

# 4단계: 매일 기록

## 먼저 읽을 것

- `docs/api-spec.md` 7장, 9장, 0장의 Record 모양
- `docs/db-design.md`의 daily_records, task_scores
- `docs/prd.md` F13~F16, F20, F21

## 이전 단계에서 미룬 것 (이 단계에서 함께 처리)

- 같은 날짜의 기록을 같은 내용으로 다시 저장해도 `updatedAt`이 바뀌게 한다 (`TimeBaseEntity.java`)
- 비어 있는 하루 한마디를 어떻게 저장할지(빈 문자열 또는 NULL)를 `docs/api-spec.md` 7장과 `docs/db-design.md`에서 확인하고, 다르면 민수에게 묻는다 (`changes/stage-1.md`)

## 기능 (순서대로, 기능 하나 끝날 때마다 테스트, 검수, 보고 뒤 멈추고 민수가 확인하면 커밋한다)

### 4-1. 기록 저장

- `PUT /api/plans/{planId}/records/{date}`. 쓰기와 고치기를 같이, 같은 날짜면 덮어쓴다
- 오늘이나 어제, 기간 안만 (400 `RECORD_DATE_NOT_ALLOWED`). 종료일 다음날의 어제(종료일) 기록은 된다
- 할 일 점수가 모두 있어야 한다 (400 `SCORES_INCOMPLETE`). 한 트랜잭션으로 저장
- 테스트: 고정 Clock으로 오늘, 어제, 그저께, 종료일 다음날

### 4-2. 기록 조회

- `GET /api/plans/{planId}/records`. 기록이 있는 날만 날짜순

### 4-3. 코치의 피코칭자 목록과 상세

- `GET /api/coach/coachees`, `GET /api/coach/coachees/{userId}`
- 뱃지와 정렬은 9장 표대로

### 4-4. 앱: 오늘 기록

- 맨 위에 목표 문장(F14). 할 일마다 0~10 점수, 하루 한마디. 오늘과 어제를 고를 수 있게
- 모든 할 일에 점수를 넣어야 저장 버튼이 눌린다

### 4-5. 앱: 내 기록

- 진행 중인 계획의 날짜별 기록. 기록이 없는 날은 "기록 없음"

### 4-6. 앱: 코치의 피코칭자 목록과 상세

- 목록(뱃지, 할 일이 있는 사람이 위), 상세(계획, 날짜별 점수와 한마디). 보기만 한다

## 마지막 기능(4-6)이 끝나면

"4단계 완료"와 함께 확인 시나리오. 기간 안의 날짜가 필요하면 테스트용으로 DB의 start_date를 당기는 방법을 알려 준다 (local에서만)
