# 4단계: 처음 계획과 달라진 것

정리한 날짜: 2026-12-16

비교한 커밋: `2a85d26`(4-1), `e0f9974`(4-1 문서), `a6dcbb2`(4-2), `fe754c4`(4-3), `cc3246f`(4-4), `c767a74`(4-5), `5994106`(4-5와 함께 고친 3단계 화면), `b85d20b`(라이브러리 버전), `2f1337c`(4-6과 함께 고친 확인창), `444e4ed`(4-6), 코드 리뷰 후속 `bbe7b9d`.
기능마다 자세한 내용은 `changes/stage-4-notes.md`에 있다.

경로 앞부분 `backend/src/main/java/com/kompass/`는 `{main}`, `backend/src/test/java/com/kompass/`는 `{test}`로 줄인다.

## 1. 문서와 다르게 만든 것

모두 민수가 정했고, 노션과 `docs/`를 함께 고쳤다.

- **하루 한마디 필수 (4-1):** api-spec 7장은 "선택, 0~300자, 없으면 빈 문자열"이었다. 필수로 바꿔 앞뒤 공백을 지운 뒤 1~300자이고, 비면 400 `VALIDATION_ERROR`다. PRD F13, api-spec 0장 Record와 7장, db-design daily_records를 고쳤다. (`{main}/record/dto/SaveRecordRequest.java`)
- **comment NOT NULL (4-1):** 위 결정에 맞춰 `daily_records.comment`를 NOT NULL로 바꿨다. NULL은 `''`로 채운 뒤 바꾼다. (`backend/src/main/resources/db/migration/V4__daily_records_comment_not_null.sql`)
- **409 범위 (4-1):** APPROVED가 아닌 계획(PENDING, REJECTED 포함)은 모두 409 `PLAN_NOT_RECORDABLE`다. 7장 "status가 APPROVED여야 한다"에 맞춰 에러 표 문구를 넓혔다.
- **코치 상세의 승인 버튼 (4-6):** PRD F21은 "보기만 한다"였다. 계획이 승인 대기면 상세 맨 아래에 "계획 승인하러 가기" 버튼을 두고, 기존 계획 승인 화면으로 보낸다. F21에 한 줄을 더했다. (`app/app/(coach)/coachee-detail.tsx`)
- **홈의 어제 기록 여부 (코드 리뷰 후속):** api-spec 7장은 "어제 기록은 `GET /api/plans/{planId}/records`로 본다"였다. 두 번째 읽기가 실패하면 홈 전체가 오류가 돼서, `GET /api/plans/current`에 `yesterdayRecorded`를 더해 한 번에 읽는다. (`{main}/plan/service/PlanService.java`, `{main}/plan/dto/CurrentPlanResponse.java`, `app/app/(coachee)/home.tsx`)

## 2. 문서에 없어서 새로 정한 것

### 서버 (4-1~4-3)

- **기록 저장 검사 순서:** 본문(400), 본인 계획(404), status(409), 날짜(400 `RECORD_DATE_NOT_ALLOWED`), taskId(400), 점수 빠짐(400 `SCORES_INCOMPLETE`) 순이다. (`{main}/record/service/RecordService.java`)
- **동시 저장:** 계획 행을 `FOR NO KEY UPDATE`로 잡아 차례로 처리하고, 뒤에 온 요청이 덮어쓴다. (`{main}/plan/repository/PlanRepository.java`의 `lockById`)
- **같은 내용 재저장의 updatedAt:** `TimeBaseEntity.touch(now)`로 바꾼다. 1단계에서 미룬 항목이다. (`{main}/global/entity/TimeBaseEntity.java`)
- **recordedDays, todayRecorded:** 3단계에서 미룬 계산을 채웠다. todayRecorded는 진행 중일 때만 본다. (`{main}/plan/service/PlanResponseAssembler.java`, `{main}/plan/service/PlanService.java`)
- **기록 조회 접근:** 계획 단건 조회의 확인을 `PlanService.findReadable`로 꺼내 함께 쓴다. 쿼리는 3번이다. (`{main}/record/service/RecordService.java`)
- **코치 목록 순서:** 응원 대기의 기다린 시각은 `reviews.created_at`이다. 이름순 규칙(한글, 영문 대문자, 영문 소문자, 그 밖의 글자)은 api-spec 9장에도 적었다. 같으면 사용자 id 순이다. (`{main}/coachee/service/CoacheeService.java`)
- **코치 상세 404:** 없는 id, 지워진 사용자, 실명 입력 전, 코치이면 404다. 가입 대기 피코칭자는 볼 수 있다.
- **dayNumber 계산 위치:** `Plan.dayNumber(today)`로 옮겨 목록과 계획 응답이 함께 쓴다. (`{main}/plan/domain/Plan.java`)

### 앱 (4-4~4-6)

- **홈 버튼:** 오늘 버튼은 진행 중이면 늘 보인다. 어제 버튼은 진행 중이고 2일째부터, 또는 복기 대기이고 어제가 종료일일 때 보인다. api-spec 7장에 적었다. (`app/app/(coachee)/home.tsx`)
- **오늘과 어제 고르기:** 홈 버튼으로 고르고 `day=today|yesterday`로 넘긴다. 날짜는 화면을 연 순간에 고정한다. (`app/app/(coachee)/today-record.tsx`)
- **앱의 한국 날짜:** 휴대폰 시계에 9시간을 더해 UTC로 읽는다. (`app/src/koreaDate.ts`)
- **점수 고르기:** 할 일마다 0~10 버튼 11개다. 저장 버튼은 점수가 다 있고 한마디가 1자 이상일 때만 눌린다.
- **타입 이름:** 0장 Record를 `DailyRecord`로 둔다. TypeScript의 `Record`와 겹쳐서다. (`app/src/types/record.ts`)
- **날짜별 기록:** 시작일부터 오늘까지(종료일을 넘지 않음) 모든 날을 보이고, 빈 날은 "기록 없음"이다. 진행 중, 복기 대기, 응원 대기일 때만 보인다. 내 기록과 코치 상세가 함께 쓴다. (`app/src/components/DayRecords.tsx`)
- **내 기록 들어가는 곳:** 홈의 진행 중, 복기 대기, 응원 대기 카드에 "내 기록 보기"를 둔다. (`app/app/(coachee)/home.tsx`)
- **코치 목록과 상세 문구:** "N일 중 M일째", "단계: 진행 중", "아직 피코칭자가 없어요.", "지금 진행하는 계획이 없어요."다. 상세는 화면에 올 때마다 다시 읽고, 다시 읽기가 실패하면 오류 화면을 보인다. (`app/app/(coach)/coachees.tsx`, `app/app/(coach)/coachee-detail.tsx`)

### 함께 고친 앞 단계 화면

- **제출 문구:** "내기"를 "제출하기"로 바꿨다. (`app/app/(coachee)/plan-edit.tsx`, `app/app/(coachee)/home.tsx`, `app/app/(coach)/plan-approval.tsx`)
- **확인창:** 계획 반려, 계획 승인, 가입 승인에 확인창을 더했다. (`app/app/(coach)/plan-approval.tsx`, `app/app/(coach)/signup-approval.tsx`)

### 버전

- **앱 라이브러리:** 민수가 expo ~58.1.3, expo-router ~58.1.0, react-native 0.88.2 등으로 올렸다. SDK 58 안의 작은 버전이다. (`app/package.json`, `app/package-lock.json`)

### 확인 방법

- **앱 새로 불러오기:** 에뮬레이터 앱이 Expo CLI와 연결이 끊겨 고친 코드가 들어가지 않은 일이 두 번 있었다. 직접 확인 전에 `npx expo start` 터미널에서 `r`을 누른다.
- **시작일 당기기 (local만):** 기간 안의 날짜가 필요하면 `plans`의 `start_date`, `end_date`를 같이 당긴다.

## 3. 나중 단계로 미룬 것

- **코치 상세의 복기, 응원글, 지난 계획:** F21에 있지만 5단계에서 붙인다. 상세 응답의 `pastPlans` 타입만 만들어 두었다. (`app/src/types/plan.ts`)
- **복기 시각 쿼리 위치:** `reviews`를 plan 저장소에서 읽는다. 5단계에서 복기 저장소를 만들 때 옮긴다. (`{main}/plan/repository/PlanRepository.java`의 `findReviewedAt`)
- **화면 확인과 디자인:** 큰 글자 설정, TalkBack과 VoiceOver, 점수 버튼 줄바꿈, 키보드 가림은 6단계 점검 무렵 아이폰과 작은 에뮬레이터에서 본다.
- **검수 선택 항목으로 둔 것:** 코치 상세의 읽기 겹침 처리 없음과 `userId` 없을 때 `NaN`, 자정 무렵 휴대폰 날짜와 서버 날짜가 어긋날 수 있는 것.

## 마무리 때 함께 한 것

- **테스트 보강:** 4-1~4-3에서 "4단계 code-review 때 다시 본다"로 미룬 테스트를 넣었다. 진행 중이 아닐 때 todayRecorded false, 지운 기록 날짜에 다시 저장, 지운 점수 제외, 기록 조회 쿼리 수(기록 없으면 2번, 있으면 3번), `compareNames`의 이모지와 빈 문자열과 전각 글자, 변수 이름 `zoeFirst`/`zoeSecond`. 기능 코드 버그는 없었다. (`{test}/record/RecordApiTest.java`, `{test}/record/service/RecordServiceTest.java`, `{test}/coachee/service/CoacheeServiceTest.java`)
- **앱 중복 함수 정리:** 8개 화면의 `messageOf`를 `app/src/api/client.ts` 하나로, 3곳의 `formatDate`를 `app/src/koreaDate.ts` 하나로 합쳤다. 화면 동작은 그대로다.

## 민수가 정해야 할 것

없음.
