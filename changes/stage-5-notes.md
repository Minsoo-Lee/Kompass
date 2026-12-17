# 5단계 기능 메모

## 5-1 (2026-12-17)

경로 앞부분 `backend/src/main/java/com/kompass/`는 `{main}`, `backend/src/test/java/com/kompass/`는 `{test}`로 줄인다.

### 정한 것

문서와 다르게 만든 것: 없음

문서에 없어 새로 정한 것 (모두 민수 확인):

- **복기와 응원글의 보이지 않는 글자:** 하루 코멘트와 같은 규칙이다. 이모지 잇기, 태그 글자, 줄바꿈은 허용하고 그 밖의 보이지 않는 글자는 400이다. `Texts.MULTILINE_VISIBLE_OR_EMOJI`를 쓴다. (`{main}/review/dto/WriteReviewRequest.java`)
- **글자 수 오류 문구:** 빈 칸과 최대 초과의 문구를 나눴다. 빈 칸은 `@NotEmpty`, 초과는 `@Size(max)`로 검사하고, 빈 글 하나에는 오류가 하나만 나온다.
  - 복기: "복기를 적어 주세요" / "복기는 2000자까지 쓸 수 있어요"
  - 하루 한마디: "하루 한마디를 적어 주세요" / "하루 한마디는 300자까지 쓸 수 있어요". 4단계 메모 4-1의 옛 문구 "하루 한마디를 1~300자로 적어 주세요"를 대신한다
  - 반려 사유: "반려 사유를 적어 주세요" / "반려 사유는 300자까지 쓸 수 있어요"
  - 목표: "목표를 적어 주세요" / "목표는 100자까지 쓸 수 있어요"
  - 할 일: "할 일을 적어 주세요" / "할 일은 30자까지 쓸 수 있어요"
  - 실명: "실명을 적어 주세요" / "실명은 20자까지 쓸 수 있어요"
  - 파일: `{main}/record/dto/SaveRecordRequest.java`, `{main}/plan/dto/RejectPlanRequest.java`, `{main}/plan/dto/CreatePlanRequest.java`, `{main}/user/dto/UpdateNameRequest.java`
- **오류 순서:** 한 칸에 오류가 둘이면 서버가 문구 글자 순으로 정렬한다. 그래서 실명이나 할 일이 너무 길면서 보이지 않는 글자도 섞이면, 앱에는 보이지 않는 글자 문구가 먼저 보인다. 두 문구 모두 맞는 안내라서 그대로 둔다. (`{main}/global/error/GlobalExceptionHandler.java`)
- **실명 칸 20자 제한:** 앱의 실명 칸도 다른 칸처럼 `maxLength`로 20자 넘게 입력되지 않게 했다. 그래서 앱의 초과 문구는 지웠다. 서버의 검사와 문구는 남긴다. (`app/app/(auth)/real-name.tsx`)
- **동시 제출:** 계획 행을 `PlanRepository.lockById`로 잡아 복기가 하나만 생긴다. 뒤에 온 요청은 409 `REVIEW_NOT_AVAILABLE`이다. (`{main}/review/service/ReviewService.java`, `{test}/review/service/ReviewServiceTest.java`)
- **Review 저장소:** `findReviewedAt`을 `PlanRepository`에서 `ReviewRepository`로 옮겼다. 쿼리는 그대로다. 코드에 있던 `TODO(5단계)`를 처리한 것이다. (`{main}/review/repository/ReviewRepository.java`, `{main}/coachee/service/CoacheeService.java`)
- **계획 응답의 review:** `PlanResponseAssembler`가 review를 채운다. 계획 하나를 만드는 경로에서만 부르므로 계획 수만큼 쿼리가 늘지 않는다. (`{main}/plan/service/PlanResponseAssembler.java`)
- **문서 반영:** 노션 API 명세 0장과 `docs/api-spec.md` 0장을 고쳤다. 보이지 않는 글자 규칙에 복기와 응원글을 더했고, 에러 응답 예시 문구를 "목표는 100자까지 쓸 수 있어요"로 바꿨다 (2026-12-17).

### 미룬 것

- **코치 알림 N4:** 복기를 내면 코치에게 가는 알림은 6단계에서 붙인다. `ReviewService`에 TODO가 있다.
- **응원글:** 계획 응답의 cheer는 아직 null이다. 5-2에서 채운다. (`{main}/plan/service/PlanResponseAssembler.java`) → 5-2에서 채웠다
- **복기 화면 글자 수 제한:** 복기 칸의 `maxLength` 2000은 5-4에서, 응원글 칸은 5-6에서 넣는다.
- **검수 선택 항목:** 토큰 없이 복기를 낼 때 401을 보는 테스트는 넣지 않았다. 다른 API와 같은 보안 설정을 쓴다. (`{test}/review/ReviewApiTest.java`)

## 5-2 (2026-12-17)

### 정한 것

문서와 다르게 만든 것: 없음

문서에 없어 새로 정한 것:

- **응원글 오류 문구:** 5-1과 같은 방식으로 나눴다. 빈 칸은 "응원글을 적어 주세요"(`@NotEmpty`), 초과는 "응원글은 2000자까지 쓸 수 있어요"(`@Size(max = 2000)`)다. 보이지 않는 글자는 `Texts.MULTILINE_VISIBLE_OR_EMOJI`로 막는다. 409 문구는 `ErrorCode`에 있던 "지금은 응원글을 쓸 수 없어요"를 쓴다. (`{main}/review/dto/WriteCheerRequest.java`)
- **복기 행이 없을 때:** 계획이 응원 대기인데 복기 행이 없으면 409 `CHEER_NOT_AVAILABLE`로 답한다. 정상 흐름에서는 생기지 않아 테스트는 없다. (`{main}/review/service/ReviewService.java`)
- **동시 제출:** 복기와 같이 계획 행을 잠근다. 동시에 내도 하나만 저장되고 나머지는 409다. 서비스 테스트로 확인했다. (`{test}/review/service/ReviewServiceTest.java`)
- **파일 위치:** 응원글은 `review` 패키지에 두었다. architecture에서 이 패키지가 복기와 응원을 함께 맡기 때문이다. 주소는 `ReviewController`, 처리는 `ReviewService.cheer()`에 더하고, `Cheer`, `CheerRepository`, `WriteCheerRequest`만 새로 만들었다.
- **계획 주인 검사:** 코치가 1명이라 하지 않는다. 지운 계획과 없는 계획만 404다.
- **응답의 cheer:** `PlanResponseAssembler`가 복기를 한 번 조회해 review와 cheer를 함께 채운다. Plan을 돌려주는 곳은 모두 이 assembler를 거치므로 계획 상세에도 cheer가 나온다. (`{main}/plan/service/PlanResponseAssembler.java`)
- **직접 확인 방식:** 터미널 명령은 스페이스바로 한 단계씩 넘기는 sh 스크립트로 준다 (민수 요청). 5-2 스크립트는 임시 폴더에 두었고 커밋하지 않는다.

### 미룬 것

- **피코칭자 알림 N3:** 응원글이 오면 피코칭자에게 가는 알림은 6단계에서 붙인다. `ReviewService`에 TODO가 있다.
- **응원글 화면 글자 수 제한:** 응원글 칸의 `maxLength` 2000은 5-6에서 넣는다 (5-1 메모와 같음).
- **검수 선택 항목:** 토큰 없이 응원글을 낼 때 401을 보는 테스트는 넣지 않았다. 5-1과 같은 이유다. (`{test}/review/CheerApiTest.java`)

## 5-3 (2026-12-17)

### 정한 것

문서와 다르게 만든 것: 없음

문서에 없어 새로 정한 것:

- **프로덕션 코드는 그대로:** 계획 상세의 review와 cheer, 지난 계획 목록(COMPLETED와 STOPPED, 최근 순), 코치 상세의 `pastPlans`는 5-1과 5-2까지 이미 되어 있었다. 검수에서도 문서와 맞다고 확인해 테스트만 더했다. (`{main}/plan/service/PlanResponseAssembler.java`, `{main}/plan/service/PlanService.java`, `{main}/coachee/service/CoacheeService.java`)
- **더한 테스트:** 중단 계획 상세가 200이고 phase가 STOPPED인지 본다. 응원글만 지우면 cheer만 null이고, 복기를 지우면 review와 cheer가 둘 다 null인지 본다. 코치 상세의 `pastPlans[].recordedDays`에서 지운 기록이 빠지는지도 본다. (`{test}/review/ReviewApiTest.java`, `{test}/review/CheerApiTest.java`, `{test}/coachee/CoacheeApiTest.java`)
- **중단 계획 테스트:** review와 cheer가 null인지는 보지 않는다. 중단 계획에는 복기가 처음부터 없어서 늘 통과하기 때문이다. 중단 계획에 복기를 내면 409가 나는지는 같은 파일의 CsvSource 테스트가 이미 본다.

### 미룬 것

없음

## 5-4 (2026-12-17)

### 정한 것

문서와 다르게 만든 것: 없음

문서에 없어 새로 정한 것:

- **응원글 보기 위치:** 따로 계획 상세 화면을 만들지 않았다. prd 화면 목록에 따로 된 계획 상세 화면이 없고, 홈의 "응원글이 도착했어요" 카드가 이미 `plan.cheer.content`를 보여 준다. 답글 버튼은 없다. 지난 계획 상세는 5-5에서 만든다. (`app/app/(coachee)/home.tsx`)
- **확인 창 문구:** 제출 전에 "복기를 낼까요? / 내고 나면 고칠 수 없어요."(취소, 제출)로 한 번 더 묻는다. (`app/app/(coachee)/review-write.tsx`)
- **쓸 수 없을 때:** 화면을 열 때 계획이 없거나 phase가 REVIEW_PENDING이 아니면 "지금은 복기를 쓸 수 없어요." 알림 창을 띄우고 홈으로 간다. 제출 중 409 `REVIEW_NOT_AVAILABLE`과 404 `NOT_FOUND`는 서버 문구를 알림 창으로 보여 주고 홈으로 간다. 400과 그 밖의 오류는 화면에 문구만 보이고 쓴 글은 남긴다.
- **입력:** 칸은 `maxLength` 2000이고 `n/2000자`를 보인다 (5-1에서 미룬 것). 앞뒤 공백을 지우고 보내며, 공백만 있으면 제출 버튼이 꺼진다. 하루 한마디와 같은 방식이다.
- **성공 뒤:** 홈으로 돌아간다. 홈이 포커스 때 다시 읽어 "응원 대기" 카드가 나온다.
- **검수 선택 항목 두 개는 그대로 두었다 (민수 확인):** 알림 문구의 마침표가 서버 문구("지금은 복기를 쓸 수 없어요", 마침표 없음)와 다르다. 오늘 기록 화면은 쓸 수 없을 때 문구와 "돌아가기" 버튼을 화면 안에 보이는데, 복기 화면은 알림 창을 띄운다.

### 미룬 것

- **응원글 칸 글자 수 제한:** 5-6에서 넣는다 (5-1 메모와 같음).
- **확인하지 않은 것:** 안드로이드에서 알림 창 바깥을 눌렀을 때의 동작은 보지 않았다.

## 5-5 (2026-12-17)

### 정한 것

문서와 다르게 만든 것: 없음

문서에 없어 새로 정한 것:

- **중단한 계획의 날짜별 기록 (민수 결정):** 시작일부터 중단한 날까지 그린다. 중단한 날은 `stoppedAt`의 한국 날짜다. 완료한 계획은 종료일까지다. 중단은 IN_PROGRESS일 때만 되므로 startDate가 늘 있다. (`app/app/(coachee)/past-plan.tsx`의 `lastRecordDate`)
- **한국 날짜 구하기:** `koreaDateOf`는 서버 시각에 9시간을 더해 날짜를 구한다. 앞 10자리를 자르지 않는다. 서버 시각은 소수점 아래 6자리일 수 있어, Hermes `Date.parse`가 못 읽지 않게 3자리로 줄인 뒤 읽는다(검수에서 찾음). (`app/src/koreaDate.ts`)
- **가는 길:** 홈 맨 아래 "설정" 위에 "지난 계획" 버튼을 두고, 계획 단계와 상관없이 늘 보인다. PRD 화면 목록 6번에 따랐다. (`app/app/(coachee)/home.tsx`)
- **목록:** 카드마다 단계("완료", "중단됨", 코치 상세와 같은 이름), 목표, "N주 (시작일 ~ 종료일)", 기록한 날 수, "자세히 보기"가 있다. 비면 "아직 지난 계획이 없어요."를 보인다. (`app/app/(coachee)/past-plans.tsx`)
- **상세:** 목표, 단계, 기간, 할 일, 내 복기, 코치의 응원글(답글 없음, F19), 날짜별 기록 순이다. 복기나 응원글이 없으면 그 칸을 숨긴다. 중단한 계획에는 "중단한 계획이라 복기와 응원글이 없어요."를 보인다. 실패하면 "다시 시도"와 "돌아가기"가 나온다. (`app/app/(coachee)/past-plan.tsx`)
- **검수 제안 세 개는 그대로 두었다:** planId 없이 열면 `/api/plans/NaN`을 부르지만, 목록에서만 들어오는 화면이다. STOPPED가 아니면 모두 "완료"로 보이지만, 목록에는 COMPLETED와 STOPPED만 온다. 카드마다 버튼 이름이 똑같이 "자세히 보기"여서 화면 읽기 기능으로는 구분하기 어렵다. (`past-plan.tsx`, `past-plans.tsx`)

### 미룬 것

- **확인하지 않은 것:** 소수점 아래 6자리 시각을 Hermes가 읽는지는 Node에서만 확인했다. 실제 휴대폰에서는 직접 확인 때 중단한 계획 상세를 열어 본다.
- **화면 읽기 기능의 버튼 이름:** 카드 버튼에 목표를 넣는 것은 정하지 않았다. 6단계 화면 점검 때 함께 본다.

## 5-6 (2026-12-17)

### 정한 것

문서와 다르게 만든 것: 없음

문서에 없어 새로 정한 것:

- **코치의 지난 계획 보기 (민수 결정):** 응원글을 내면 계획이 COMPLETED가 되어 `currentPlan`에서 빠진다. 그 뒤에도 복기와 응원글을 보도록(F21) 피코칭자 상세 아래에 `pastPlans` 목록(서버 순서, 최근 순)을 두었다. 카드는 단계(완료, 중단됨), 목표, "N주 (시작일 ~ 종료일)", "복기와 응원글 보기" 버튼이다. 비면 "아직 지난 계획이 없어요."를 보인다. 지난 계획의 날짜별 기록은 보이지 않는다. (`app/app/(coach)/coachee-detail.tsx`)
- **가는 길:** 지금 계획이 CHEER_PENDING일 때만 피코칭자 상세에 "복기 보고 응원글 쓰기" 버튼이 나온다. 이 버튼과 지난 계획 카드는 모두 같은 `review-cheer` 화면을 planId로 연다. 화면은 `GET /api/plans/{planId}`로 읽는다. (`app/app/(coach)/review-cheer.tsx`)
- **단계별 표시:** 화면 제목은 "복기와 응원글"이다. 단계마다 이렇게 보인다.
  - CHEER_PENDING: 복기와 응원글 칸
  - COMPLETED: 복기와 "내 응원글"을 보기만 함
  - STOPPED: "중단한 계획이라 복기와 응원글이 없어요."
  - 그 밖: "아직 복기가 없어요."
- **응원글 쓰기:** 복기 쓰기(5-4)와 같은 방식이다.
  - 입력: `maxLength` 2000이고 `n/2000자`를 보인다(5-1, 5-2에서 미룬 것). 앞뒤 공백을 지우고 보내며, 공백만 있으면 "제출"이 꺼진다.
  - 확인 창: 제출 전에 "응원글을 낼까요? / 내고 나면 고칠 수 없어요."(취소, 제출)로 묻는다.
  - 오류: 409 `CHEER_NOT_AVAILABLE`과 404 `NOT_FOUND`는 서버 문구를 알림 창으로 보이고 돌아간다. 그 밖의 오류는 화면에 문구를 보이고 쓴 글을 남긴다.
  - 성공 뒤: 피코칭자 상세로 돌아간다. 상세는 화면에 다시 들어올 때 새로 읽는다.
  - API: `writeCheer`를 썼다. (`app/src/api/plans.ts`)
- **뒤로 버튼:** `(coach)/review-cheer`를 `withBackButton`으로 등록했다. (`app/app/_layout.tsx`)
- **직접 확인 스크립트:** 5-5와 같은 형식이고, 커밋하지 않는다.
  - 하는 일: curl로 계획을 만들고 승인한다. 종료일을 어제로 당기고, 둘째 계획을 중단한다. 앱 순서는 `[앱]` 단계로 보인다.
  - 위치: 임시 폴더(scratchpad)

### 미룬 것

- **복기 쓰기 화면의 뒤로 버튼:** `(coachee)/review-write`가 `_layout.tsx`에 등록되지 않아 뒤로 버튼 줄이 없다(5-6 구현 중 찾음). 언제 고칠지는 민수가 아직 정하지 않았다.
- **검수 선택 항목:** 안드로이드에서 409나 404 알림 창 바깥을 누르면 창만 닫히고 화면에 남는다. 다시 내도 409가 날 뿐이다. `{ cancelable: false }`로 고친다면 review-write와 함께 고친다. 6단계 화면 점검 때 본다. (`app/app/(coach)/review-cheer.tsx`, `app/app/(coachee)/review-write.tsx`)
- **화면 읽기 기능의 버튼 이름:** 지난 계획 카드의 버튼 이름이 모두 "복기와 응원글 보기"다. 5-5와 같이 6단계 화면 점검 때 본다.
- **확인하지 않은 것:** 409와 404 알림 창은 실제로 띄워 보지 않았다.
