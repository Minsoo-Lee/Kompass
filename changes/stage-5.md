# 5단계: 처음 계획과 달라진 것

정리한 날짜: 2026-12-18

비교한 커밋: `727e0fc`(보이지 않는 글자 규칙을 docs에 옮김), `4589644`(5-1 문서), `b2def49`(5-1과 함께 고친 글자 수 오류 문구), `a5d17f7`(5-1), `b0dcbab`(5-2), `af60fca`(5-3), `b59b1d3`(5-4), `1df05cf`(5-5), `a88c036`(5-6), 코드 리뷰 후속 `8eddb2f`.
기능마다 자세한 내용은 `changes/stage-5-notes.md`에 있다.

경로 앞부분 `backend/src/main/java/com/kompass/`는 `{main}`, `backend/src/test/java/com/kompass/`는 `{test}`로 줄인다.

## 1. 문서와 다르게 만든 것

없음. 문서에 없던 결정은 아래 2번에 모았고, 그중 문서를 함께 고친 것은 2번 맨 끝에 적었다.

## 2. 문서에 없어서 새로 정한 것

### 서버 (5-1~5-3)

- **복기와 응원글의 보이지 않는 글자:** 하루 코멘트와 같은 규칙이다. 이모지 잇기, 태그 글자, 줄바꿈은 허용하고, 그 밖의 보이지 않는 글자는 400이다. 둘 다 `Texts.MULTILINE_VISIBLE_OR_EMOJI`를 쓴다. (`{main}/review/dto/WriteReviewRequest.java`, `{main}/review/dto/WriteCheerRequest.java`)
- **글자 수 오류 문구:** 빈 칸(`@NotEmpty`)과 초과(`@Size(max)`)의 문구를 나눠, 빈 글 하나에는 오류가 하나만 나온다. 복기, 응원글, 하루 한마디, 반려 사유, 목표, 할 일, 실명 모두 "~을 적어 주세요" / "~는 N자까지 쓸 수 있어요"다. 4-1의 옛 문구 "하루 한마디를 1~300자로 적어 주세요"를 대신한다. (`{main}/record/dto/SaveRecordRequest.java`, `{main}/plan/dto/CreatePlanRequest.java`, `{main}/plan/dto/RejectPlanRequest.java`, `{main}/user/dto/UpdateNameRequest.java`)
- **오류 순서:** 한 칸에 오류가 둘이면 문구 글자 순으로 정렬한다. 두 문구 모두 맞는 안내라서 그대로 둔다. (`{main}/global/error/GlobalExceptionHandler.java`)
- **앱의 실명 칸:** 다른 칸처럼 `maxLength` 20으로 막고, 앱의 초과 문구는 지웠다. 서버 검사는 남긴다. (`app/app/(auth)/real-name.tsx`)
- **동시 제출:** 복기와 응원글은 계획 행을 `PlanRepository.lockById`로 잡는다. 하나만 저장되고, 뒤에 온 요청은 409다. (`{main}/review/service/ReviewService.java`, `{test}/review/service/ReviewServiceTest.java`)
- **파일 위치:** 응원글은 architecture대로 `review` 패키지에 두었다. 주소는 `ReviewController`, 처리는 `ReviewService.cheer()`다. `Cheer`, `CheerRepository`, `WriteCheerRequest`만 새로 만들었다.
- **Review 저장소:** `findReviewedAt`을 `PlanRepository`에서 `ReviewRepository`로 옮겼다. 코드의 `TODO(5단계)`를 처리한 것이다. (`{main}/review/repository/ReviewRepository.java`, `{main}/coachee/service/CoacheeService.java`)
- **계획 응답의 review와 cheer:** `PlanResponseAssembler`가 복기를 한 번 조회해 둘을 함께 채운다. Plan을 돌려주는 곳은 모두 이 assembler를 거친다. (`{main}/plan/service/PlanResponseAssembler.java`)
- **응원글의 계획 주인 검사:** 코치가 1명이라 하지 않는다. 지운 계획과 없는 계획만 404다. 응원 대기인데 복기 행이 없으면 409 `CHEER_NOT_AVAILABLE`이다(정상 흐름에서는 생기지 않음).
- **5-3은 테스트만:** 계획 상세의 review와 cheer, 지난 계획 목록, 코치 상세의 `pastPlans`는 5-1과 5-2에서 이미 되어 있었다. 중단 계획 상세, 응원글과 복기를 지웠을 때, `recordedDays`를 보는 테스트를 더했다. (`{test}/review/ReviewApiTest.java`, `{test}/review/CheerApiTest.java`, `{test}/coachee/CoacheeApiTest.java`)

### 앱 (5-4~5-6)

- **응원글 보기 위치 (5-4):** 피코칭자용 계획 상세 화면은 따로 만들지 않았다. 홈의 "응원글이 도착했어요" 카드가 응원글을 보여 주고, 답글 버튼은 없다. (`app/app/(coachee)/home.tsx`)
- **복기 쓰기 (5-4):** 2000자 칸에 `n/2000자`를 보이고, 앞뒤 공백을 지우고 보낸다. 공백만 있으면 제출이 꺼진다. 제출 전에 확인 창을 띄운다. 쓸 수 없는 단계이거나 409/404면 알림 창을 띄우고 홈으로 간다. 그 밖의 오류는 쓴 글을 남긴다. (`app/app/(coachee)/review-write.tsx`)
- **지난 계획 (5-5):** 홈 맨 아래 "설정" 위에 "지난 계획" 버튼이 늘 보인다. 목록 카드에는 단계, 목표, 기간, 기록한 날 수가 있다. 상세는 목표, 단계, 기간, 할 일, 복기, 응원글, 날짜별 기록 순이다. (`app/app/(coachee)/past-plans.tsx`, `app/app/(coachee)/past-plan.tsx`)
- **중단한 계획의 날짜별 기록 (5-5, 민수 결정):** 시작일부터 중단한 날(`stoppedAt`의 한국 날짜)까지 그린다. (`app/app/(coachee)/past-plan.tsx`의 `lastRecordDate`)
- **서버 시각을 한국 날짜로 (5-5):** `koreaDateOf`는 9시간을 더해 날짜를 구한다. 소수점 아래 6자리 시각은 Hermes가 읽게 3자리로 줄인다. (`app/src/koreaDate.ts`)
- **코치의 지난 계획 보기 (5-6, 민수 결정):** 응원글을 내면 계획이 `currentPlan`에서 빠진다. 그래서 피코칭자 상세 아래에 `pastPlans` 목록을 두어 복기와 응원글을 계속 보게 했다(F21). 지난 계획의 날짜별 기록은 보이지 않는다. (`app/app/(coach)/coachee-detail.tsx`)
- **복기와 응원글 화면 (5-6):** 응원 대기일 때 "복기 보고 응원글 쓰기" 버튼과 지난 계획 카드가 같은 `review-cheer` 화면을 연다. 응원 대기면 입력, 완료면 보기만, 중단이면 안내 문구다. 응원글 쓰기는 복기 쓰기와 같은 방식이다. (`app/app/(coach)/review-cheer.tsx`, `app/src/api/plans.ts`의 `writeCheer`, `app/app/_layout.tsx`)
- **복기 확인 창의 어제 기록 안내 (코드 리뷰 후속, 민수 확인):** 복기를 내면 status가 REVIEWED가 되어, 종료일 다음 날에도 쓸 수 있던 종료일 기록이 막힌다. api-spec 7장 규칙대로라서 서버와 문서는 그대로 둔다. 종료일 다음 날에만 확인 창 본문을 "내고 나면 고칠 수 없고, 어제 기록도 더 쓸 수 없어요."로 바꾼다. (`app/app/(coachee)/review-write.tsx`)

### 직접 확인

- **단계별 sh 스크립트 (민수 요청):** 터미널 명령은 스페이스바로 한 단계씩 넘기는 bash 스크립트로 준다. 5-5 형식을 따르고, 시작할 때 노란 `문항 N개`를 보인다. 스크립트는 임시 폴더에 두고 커밋하지 않는다.

### 문서를 함께 고친 것

- **api-spec 0장 (5-1, 2026-12-17):** 노션 API 명세와 `docs/api-spec.md`를 고쳤다. 보이지 않는 글자 규칙에 복기와 응원글을 더했고, 에러 응답 예시 문구를 "목표는 100자까지 쓸 수 있어요"로 바꿨다. 노션에 있던 2026.12.14 보이지 않는 글자 규칙도 `docs/`에 옮겼다(`727e0fc`).

## 3. 나중 단계로 미룬 것

- **알림 N3, N4 (6단계):** 응원글이 오면 피코칭자에게(N3), 복기를 내면 코치에게(N4) 가는 알림이다. `ReviewService`에 TODO가 있다. (`{main}/review/service/ReviewService.java`)
- **안드로이드 알림 창 바깥 누르기 (6단계 화면 점검):** 409나 404 알림 창 바깥을 누르면 창만 닫히고 화면에 남는다. 고친다면 `{ cancelable: false }`로 복기 쓰기와 응원글 화면을 함께 고친다. (`app/app/(coachee)/review-write.tsx`, `app/app/(coach)/review-cheer.tsx`)
- **화면 읽기 기능의 버튼 이름 (6단계 화면 점검):** 지난 계획 카드의 버튼 이름이 카드마다 같다("자세히 보기", "복기와 응원글 보기"). (`app/app/(coachee)/past-plans.tsx`, `app/app/(coach)/coachee-detail.tsx`)
- **실제 기기에서 확인하지 않은 것 (직접 확인 때):** 소수점 아래 6자리 시각을 Hermes가 읽는지, 409와 404 알림 창.
- **토큰 없이 복기와 응원글을 낼 때 401 테스트:** 넣지 않았다. 다른 API와 같은 보안 설정을 쓴다. 따로 정한 단계는 없다. (`{test}/review/ReviewApiTest.java`, `{test}/review/CheerApiTest.java`)

## 민수가 정해야 할 것

- **복기 쓰기 화면의 뒤로 버튼:** `(coachee)/review-write`가 `app/app/_layout.tsx`에 등록되지 않아 뒤로 버튼 줄이 없다. 5-6 구현 중에 찾았다. 언제 고칠지 정해야 한다.
- **복기 화면의 검수 선택 항목:** 5-4 검수 선택 항목 두 개(알림 문구 마침표, 쓸 수 없을 때 알림 창과 화면 안 문구의 차이)는 민수 확인으로 그대로 두었다. 6단계 화면 점검 때 다시 볼지 정하면 된다.
