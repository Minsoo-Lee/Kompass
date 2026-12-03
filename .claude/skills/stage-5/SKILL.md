---
name: stage-5
description: kompass 개발 5단계(복기와 응원). 복기, 응원글, 지난 계획
disable-model-invocation: true
---

# 5단계: 복기와 응원

## 먼저 읽을 것

- `docs/api-spec.md` 8장, 5장의 `GET /api/plans`와 `GET /api/plans/{planId}`, 0장의 PlanSummary
- `docs/db-design.md`의 reviews, cheers
- `docs/prd.md` F16(지난 계획), F17~F19, F21

## 기능 (순서대로, 기능 하나 끝날 때마다 테스트, 검수, 보고 뒤 멈추고 민수가 확인하면 커밋한다)

### 5-1. 복기 쓰기

- `POST /api/plans/{planId}/review`. phase REVIEW_PENDING일 때만, 1~2000자, 한 번만
- 저장 뒤 status REVIEWED. 코치 알림(N4)은 6단계에서 붙인다
- 테스트: 종료 전, 이미 낸 뒤, 중단된 계획은 409 `REVIEW_NOT_AVAILABLE`

### 5-2. 응원글 쓰기

- `POST /api/coach/plans/{planId}/cheer`. phase CHEER_PENDING일 때만, 1~2000자, 한 번만
- 저장 뒤 status COMPLETED. 피코칭자 알림(N3)은 6단계에서 붙인다
- 테스트: 409 `CHEER_NOT_AVAILABLE`, 코치가 아니면 403

### 5-3. 계획 상세와 지난 계획에 복기, 응원글 넣기

- 계획 상세 응답에 복기와 응원글이 들어가는지, 지난 계획 목록(COMPLETED, STOPPED, 최근 순)이 맞는지 확인하고 빠진 곳을 채운다
- 코치의 피코칭자 상세(`pastPlans`)도 같이 확인

### 5-4. 앱: 복기 쓰기와 응원글 보기

- 홈의 "복기 쓰기" 카드 → 복기 쓰기 화면 (제출 전 한 번 더 확인: 제출하면 고칠 수 없음)
- 응원글이 오면 계획 상세에서 보기. 답글은 없다

### 5-5. 앱: 지난 계획

- 지난 계획 목록과 상세 (목표, 할 일, 날짜별 기록, 복기, 응원글)

### 5-6. 앱: 코치의 복기 보기와 응원글 쓰기

- 피코칭자 상세에서 복기 보기, 응원글 쓰기 (제출 전 한 번 더 확인)

## 마지막 기능(5-6)이 끝나면

"5단계 완료"와 함께 확인 시나리오. 종료일이 어제인 계획이 필요하므로 local에서 start_date와 end_date를 당기는 방법을 알려 준다: coachee1 복기 제출 → coach 응원글 → coachee1에서 응원글과 지난 계획 확인
