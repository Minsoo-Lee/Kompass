# 4단계 기능 메모

## 4-1 (2026-12-15)

경로 앞부분 `backend/src/main/java/com/kompass/`는 `{main}`, `backend/src/test/java/com/kompass/`는 `{test}`로 줄인다.

### 정한 것

문서와 다르게 만든 것:

- **하루 한마디 필수:** api-spec 7장은 "선택, 0~300자, 없으면 빈 문자열"이지만, 하루 한마디를 필수로 바꿨다(민수 결정). `Texts.trim` 뒤 1~300자이고, 없거나 비었거나 공백뿐이면 400 `VALIDATION_ERROR`다. 사유는 "하루 한마디를 1~300자로 적어 주세요"다. 글자 규칙은 반려 사유와 같은 `Texts.MULTILINE_VISIBLE_OR_EMOJI`(줄바꿈 허용)다. (`{main}/record/dto/SaveRecordRequest.java`)
- **comment NOT NULL:** `daily_records.comment`를 V4 마이그레이션으로 NOT NULL로 바꿨다(민수 결정). NULL을 `''`로 채운 뒤 바꾼다. (`backend/src/main/resources/db/migration/V4__daily_records_comment_not_null.sql`, `{test}/global/db/InitMigrationTest.java`)
- **문서 반영:** 노션의 API 명세(0장 Record, 7장, 에러 표), DB 설계(daily_records), PRD(F13)와 `docs/`의 같은 곳을 고쳤다(2026-12-15).

문서에 없어 새로 정한 것 (모두 민수 확인):

- **검사 순서:** 본문 검증(400), 계획 행 잠금 뒤 본인 계획인지(404), status(409 `PLAN_NOT_RECORDABLE`), 날짜(400 `RECORD_DATE_NOT_ALLOWED`), taskId(400 `VALIDATION_ERROR`), 점수 빠짐(400 `SCORES_INCOMPLETE`) 순서다. 계획이 끝났다는 것이 더 근본적인 이유라서 status를 날짜보다 먼저 본다. (`{main}/record/service/RecordService.java`)
- **409 범위:** APPROVED가 아닌 계획(PENDING, REJECTED 포함)은 모두 409 `PLAN_NOT_RECORDABLE`다. 7장 "status가 APPROVED여야 한다"를 따랐고, 에러 표 문구도 넓혔다.
- **잘못된 taskId:** 다른 계획의 taskId나 같은 taskId 중복은 400 `VALIDATION_ERROR`이고 `fieldErrors`는 빈 배열이다. 사람이 고칠 칸이 아니라서 이유를 붙이지 않는다.
- **새 문구:** taskId가 없으면 "모든 할 일에 점수를 매겨 주세요", 점수가 없거나 0~10 밖이면 `scores[0].score` "0~10점으로 매겨 주세요"다. `scores: []`는 400 `SCORES_INCOMPLETE`다.
- **날짜 모양이 틀린 주소:** 기존 예외 처리기대로 400 `VALIDATION_ERROR`다.
- **동시 저장:** 계획 행을 `PlanRepository.lockById`(FOR NO KEY UPDATE)로 잡아 같은 계획의 저장을 차례로 처리한다. 뒤에 온 요청이 덮어쓴다. (`RecordService.java`, `{test}/record/service/RecordServiceTest.java`)
- **같은 내용 재저장의 updatedAt:** `TimeBaseEntity.touch(now)`가 updatedAt을 직접 바꿔 UPDATE가 나가게 한다. 시각은 Clock에서 받고 마이크로초에서 자른다. 1단계에서 미룬 항목이다. (`{main}/global/entity/TimeBaseEntity.java`, `{main}/record/domain/DailyRecord.java`, `{test}/global/entity/EntityTest.java`)
- **응답 점수 순서:** Record의 scores는 할 일 position 순서다. (`{main}/record/dto/RecordResponse.java`)
- **recordedDays:** 계획 하나는 count 쿼리로 센다. 지난 계획 목록은 GROUP BY 쿼리 한 번으로 센다. 3단계에서 미룬 항목이다. (`{main}/plan/service/PlanResponseAssembler.java`, `{main}/record/repository/DailyRecordRepository.java`)
- **todayRecorded:** phase가 IN_PROGRESS일 때만 오늘 기록이 있는지 보고, 그 밖에는 false다. 3단계에서 미룬 항목이다. (`{main}/plan/service/PlanService.java`)

### 미룬 것

- **앱 연결:** 앱이 comment를 비우거나 보내지 않으면 400이 난다. 4-4 오늘 기록 화면에서 한마디 칸도 필수로 만든다.
- **검수 선택 항목:** 진행 중이 아닐 때 `todayRecorded`가 false인지 보는 테스트와, 지운 기록이 있는 날짜에 다시 저장되는지 보는 테스트는 넣지 않았다. v1에는 기록을 지우는 경로가 없다. 4단계 code-review 때 다시 본다. (`{test}/record/RecordApiTest.java`)

## 4-2 (2026-12-15)

경로 줄임은 4-1과 같다.

### 정한 것

- **접근 확인 재사용:** `GET /api/plans/{planId}`의 접근 확인을 `PlanService.findReadable(LoginUser, planId)`로 꺼내 기록 조회에서도 쓴다. 코치이거나 계획을 쓴 사람이면 통과하고, 아니면 404 `NOT_FOUND`다. 지운 계획도 404다. (`{main}/plan/service/PlanService.java`, `{main}/record/service/RecordService.java`)
- **지워진 사용자의 계획:** 계획 단건 조회와 같게, 사용자가 지워졌는지는 보지 않는다. 새 규칙을 만들지 않으려고 그대로 맞췄다.
- **쿼리 수:** 계획, 기록 목록, 점수(IN 절 한 번)로 3번이다. 점수는 PlanTask와 JOIN해 position 순서로 가져온다. 기록이 없으면 점수 쿼리를 건너뛴다. (`{main}/record/repository/DailyRecordRepository.java`, `{main}/record/repository/TaskScoreRepository.java`)
- **지운 행:** 지운 daily_record와 task_score는 응답에서 빠진다.

### 미룬 것

- **검수 선택 항목:** 지운 task_score가 빠지는지 보는 테스트, 쿼리가 3번인지 세는 테스트는 넣지 않았다. v1에는 점수를 지우는 경로가 없다. 4단계 code-review 때 다시 본다. (`{test}/record/RecordApiTest.java`)

## 4-3 (2026-12-16)

`GET /api/coach/coachees`, `GET /api/coach/coachees/{userId}`를 만들었다.

### 정한 것

문서와 다르게 만든 것: 없음

문서에 없어 새로 정한 것 (모두 민수 확인):

- **응원 대기의 기다린 시각:** 복기를 쓴 시각(`reviews.created_at`)이다. 가입 대기는 `name_created_at`, 계획 승인 대기는 `submitted_at`이다. (`{main}/coachee/service/CoacheeService.java`, `{main}/plan/repository/PlanRepository.java`의 `findReviewedAt`)
- **기다린 시각이 비었을 때:** 기다리는 묶음의 맨 뒤로 보낸다. `name_created_at`이 NULL이거나, REVIEWED인데 복기 행이 없을 때다.
- **이름순:** 글자 하나씩 비교한다. 묶음 순서는 한글, 영문 대문자(A-Z), 영문 소문자(a-z), 그 밖의 글자(숫자, 띄어쓰기, 기호)다. 같은 묶음 안은 유니코드 순이고(한글 완성형은 가나다순), 앞 글자가 모두 같으면 짧은 이름이 앞이다. 한글 묶음은 `Character.UnicodeScript.HANGUL`이라 낱자모(ㄱ, ㅏ)도 들어가고, "ㄱ"이 "가"보다 앞이다. 실명에 쓰일 일이 드물어 그대로 둔다. (`CoacheeService.compareNames`)
- **같은 값일 때:** 기다린 시각이나 이름이 같으면 사용자 id 순이다.
- **상세 404:** 없는 id, 지워진 사용자, 실명 입력 전(NAME_REQUIRED), 코치이면 404 `NOT_FOUND`다. 목록에서 빼는 사람과 같다.
- **가입 대기 사용자의 상세:** 목록에 나오므로 가입 대기(PENDING) 피코칭자도 상세를 볼 수 있다.
- **상세의 currentPlan:** 끝나지 않은 계획 중 가장 최근 것이다. 계획은 한 번에 하나라서 문서의 "COMPLETED, STOPPED가 아닌 가장 최근 계획"과 결과가 같다.
- **dayNumber 계산:** `PlanResponseAssembler`에 있던 식을 `Plan.dayNumber(today)`로 옮겨 목록과 계획 응답이 함께 쓴다. 식은 그대로다. (`{main}/plan/domain/Plan.java`, `{main}/plan/service/PlanResponseAssembler.java`)
- **쿼리 수:** 목록은 사람 수와 상관없이 3번이다(사용자, 사람마다 최근 계획 `DISTINCT ON`, 복기 시각 IN 절). 테스트는 Hibernate 통계를 그 테스트 안에서만 켰다가 끈다. 테스트를 병렬로 돌리면 숫자가 섞일 수 있다. (`{test}/coachee/service/CoacheeServiceTest.java`)

### 미룬 것

- **복기 시각 쿼리 위치:** `reviews`를 plan 저장소에서 네이티브 쿼리로 읽는다. 5단계에서 복기 저장소를 만들 때 옮긴다. (`{main}/plan/repository/PlanRepository.java`)
- **검수 선택 항목:** `compareNames`에 이모지, 빈 문자열, 전각 글자를 넣는 단위 테스트는 넣지 않았다. 테스트 변수 이름 `zoeA`, `zoeB`가 id 순서와 반대라 헷갈린다. 4단계 code-review 때 다시 본다. (`{test}/coachee/service/CoacheeServiceTest.java`)
- **문서 반영:** api-spec 9장의 "이름순"에 위 규칙을 적는 일은 이 메모를 확인한 뒤 노션과 `docs/api-spec.md`에 한다.

## 4-4 (2026-12-16)

앱의 오늘 기록 화면과 홈의 기록 버튼을 만들었다. 경로 앞부분 `app/`은 그대로 적는다.

### 정한 것

문서와 다르게 만든 것: 없음

문서에 없어 새로 정한 것 (모두 민수 확인):

- **홈 오늘 버튼:** 진행 중 카드에 늘 보인다. `todayRecorded`가 false면 "오늘 기록하기", true면 "오늘 기록 수정하기"다. 기록한 뒤에도 고칠 수 있어야 해서(F15) 숨기지 않는다. (`app/app/(coachee)/home.tsx`)
- **홈 어제 버튼:** 진행 중이고 `dayNumber > 1`일 때, 또는 복기 대기이고 어제가 종료일일 때만 보인다. 어제 기록이 없으면 "어제 기록하기", 있으면 "어제 기록 수정하기"다. 종료일 다음날의 어제 기록(api-spec 7장)에 들어갈 길을 만들려고 복기 대기 카드에도 둔다. (`app/app/(coachee)/home.tsx`)
- **어제 기록 확인:** 서버 API를 새로 만들지 않고, 홈이 어제 버튼을 보일 때만 `GET /api/plans/{planId}/records`를 불러 어제 날짜가 있는지 본다. (`app/app/(coachee)/home.tsx`, `app/src/api/records.ts`)
- **오늘과 어제 고르기:** 홈 버튼으로 고르고 `day=today|yesterday`로 넘긴다. 기록 화면 안에는 전환이 없다. 날짜는 화면을 연 순간에 고정한다. (`app/app/(coachee)/today-record.tsx`)
- **앱의 오늘 날짜:** 휴대폰 시계에 9시간을 더해 UTC로 읽어 한국 날짜를 구한다. 휴대폰 시간대와 상관없고, 시계가 틀리면 저장 때 서버가 막고 그 문구를 보여 준다. (`app/src/koreaDate.ts`)
- **점수 고르기:** 할 일마다 0~10 버튼 11개다. 읽어 주기에는 "할 일 이름 n점"으로 읽힌다. (`app/app/(coachee)/today-record.tsx`)
- **저장 버튼:** 모든 할 일에 점수가 있고 한마디가 앞뒤 공백을 지운 뒤 1자 이상일 때만 눌린다. 4-1의 한마디 필수 결정을 따른다. 성공하면 홈으로 돌아간다.
- **타입 이름:** 0장 Record를 `DailyRecord`로 둔다. TypeScript에 같은 이름 `Record`가 있어서다. 필드는 문서와 같다. (`app/src/types/record.ts`)
- **검수 선택 항목, 그대로 둠:**
  - 홈의 어제 기록 읽기가 실패하면 홈 오류 문구가 뜬다. 실패는 인터넷이나 서버 문제뿐이라 계획 읽기 실패와 같게 다룬다. 어제 버튼만 숨기면 말없이 사라져 더 헷갈린다.
  - 저장 때 409 `PLAN_NOT_RECORDABLE`, 400 `RECORD_DATE_NOT_ALLOWED`는 문구만 보여 준다. 자정을 넘긴 어제 기록, 다른 기기에서 중단, 틀린 휴대폰 시계일 때만 나고, 뒤로 가면 홈이 맞는 버튼을 보여 준다.
  - 300자는 trim 전, 이모지는 2자로 센다. 라디오 상태는 `selected`다. 둘 다 계획 작성 화면과 같은 방식이다.

### 미룬 것

- **문서 반영:** 홈 오늘·어제 버튼 규칙을 api-spec 5장 홈 카드 표에 적는 일은 이 메모를 확인한 뒤 노션과 `docs/api-spec.md`에 한다.
- **화면 확인:** 큰 글자 설정에서 점수 버튼 줄바꿈과 키보드 가림은 아이폰 Expo Go와 작은 에뮬레이터에서 직접 본다. 화면 디자인 맞추기는 6단계 점검 무렵에 한다.

## 4-5 (2026-12-16)

앱의 내 기록 화면과 홈의 "내 기록 보기" 버튼을 만들었다. 경로 앞부분 `app/`은 그대로 적는다.

### 정한 것

문서와 다르게 만든 것: 없음

문서에 없어 새로 정한 것 (모두 민수 확인):

- **들어가는 곳:** 홈의 진행 중(IN_PROGRESS), 복기 대기(REVIEW_PENDING), 응원 대기(CHEER_PENDING) 카드에 "내 기록 보기" 버튼을 둔다. 복기를 쓰기 전에도 기록을 돌아볼 수 있게 했다. 그 밖의 단계로 들어오면 "지금은 볼 기록이 없어요"와 "돌아가기"가 나온다. (`app/app/(coachee)/home.tsx`, `app/app/(coachee)/my-records.tsx`)
- **보여 줄 날짜:** 시작일부터 오늘까지(종료일을 넘지 않음) 모든 날을 시작일이 맨 위로 날짜순으로 보여 준다. 서버 응답 순서와 같다. 날짜는 4-4의 `koreaToday`, `addDays`로 구한다. (`app/app/(coachee)/my-records.tsx`의 `recordDates`, `app/src/koreaDate.ts`)
- **날마다 보이는 것:** "12월 14일 · 1일째" 줄, 할 일마다 이름과 "n점"(plan.tasks 순서), 하루 한마디. 기록이 없는 날은 0점이 아니라 "기록 없음"만 보인다(PRD 4장 빈 날). 보기만 하고 고치기는 없다. 맨 위에 목표 문장을 오늘 기록 화면과 같은 모양으로 둔다.
- **점수가 빠진 할 일:** 기록은 있는데 어떤 할 일의 점수만 없으면 그 칸에 "기록 없음"이 나온다. 서버가 점수 빠짐을 막으므로 실제로는 나오지 않는다.
- **화면 읽기:** 날짜 줄은 가운뎃점 없이 "12월 14일 1일째"로 읽는다. 할 일 줄은 이름과 점수를 한 칸으로 묶어 "걷기 8점", 점수가 없으면 "걷기 기록 없음"으로 읽는다. 오늘 기록 화면의 "할 일 이름 n점"과 맞췄다. (`app/app/(coachee)/my-records.tsx`)
- **뒤로 가기 줄:** 오늘 기록 화면처럼 `withBackButton`을 붙였다. (`app/app/_layout.tsx`)
- **검수 선택 항목, 그대로 둠:**
  - 휴대폰 시계가 틀려 진행 중인데 날짜 칸이 비면 목표만 보이고 안내 문구가 없다. 드문 경우다.
  - 하루 한마디 위에 "한마디" 같은 머리글이 없다. 화면 디자인 때 본다.
  - `messageOf`, `formatDate`가 다른 화면에 이어 한 번 더 복사됐다. `Plan & { startDate: string; endDate: string }` 타입이 두 번 적혀 있다.
  - 20주면 날짜 칸 140개를 한 번에 그린다. 느리면 그때 목록 방식을 바꾼다.

### 함께 고친 것 (3단계 화면, 따로 커밋)

- **제출 문구:** "내기"를 "제출하기"로, "다시 내기"를 "다시 제출하기"로, 홈 반려 카드의 "고쳐서 다시 내기"를 "고쳐서 다시 제출하기"로 바꿨다. 코치 화면의 "고쳐서 다시 낸 계획"도 "고쳐서 다시 제출한 계획"으로 바꿨다. (`app/app/(coachee)/plan-edit.tsx`, `app/app/(coachee)/home.tsx`, `app/app/(coach)/plan-approval.tsx`)
- **반려 확인창:** "반려 보내기"를 누르면 "계획을 반려할까요?" / "적은 사유가 피코칭자에게 전해져요." 창이 뜨고, "반려"를 누를 때만 보낸다. "취소"를 누르면 적은 사유가 남는다. 계획 중단 확인창과 같은 모양이다. (`app/app/(coach)/plan-approval.tsx`)
- **확인 때 알게 된 것:** 에뮬레이터의 Expo Go가 수정 전 화면 코드를 계속 쓰고 있어 고친 것이 보이지 않았다. Expo Go를 강제로 끄고 다시 열어 해결했다.

### 미룬 것

- **화면 확인:** 큰 글자 설정과 TalkBack, VoiceOver 소리는 아이폰 Expo Go와 작은 에뮬레이터에서 직접 본다. 화면 디자인 맞추기는 6단계 점검 무렵에 한다.
- **복사된 작은 함수 정리:** `messageOf`, `formatDate` 중복은 4단계 code-review 때 함께 본다.

## 4-6 (2026-12-16)

문서에 없어 새로 정한 것 (모두 민수 확인):

- **목록:** 기존 버튼(가입 대기, 계획 승인 대기, 설정) 아래에 피코칭자 목록을 붙였다. 서버가 준 순서 그대로 쓰고 앱에서 다시 정렬하지 않는다. 칸마다 실명, 뱃지 한국어 이름(api-spec 9장 표), 계획이 있으면 목표, 진행 중이면 "N일 중 M일째"를 보인다. 비면 "아직 피코칭자가 없어요."다. 화면에 올 때마다 다시 읽는다. (`app/app/(coach)/coachees.tsx`, `app/src/api/coachees.ts`, `app/src/types/coachee.ts`)
- **상세:** 맨 위 큰 제목이 실명이다. currentPlan의 목표, "단계: 진행 중" 모양의 단계, 기간, 할 일을 보인다. currentPlan이 null이면 "지금 진행하는 계획이 없어요."다. (`app/app/(coach)/coachee-detail.tsx`)
- **날짜별 기록:** 단계가 진행 중, 복기 대기, 응원 대기일 때만 보인다. 4-5 내 기록 화면과 같은 기준이다. 4-5의 날짜별 부분을 `DayRecords`로 꺼내 두 화면이 함께 쓴다. 내 기록 화면의 모양과 읽기 문구는 바뀌지 않았다. (`app/src/components/DayRecords.tsx`, `app/app/(coachee)/my-records.tsx`)
- **계획 승인하러 가기 버튼:** 계획이 승인 대기면 상세 맨 아래에 버튼을 둔다. 누르면 승인 대기 목록 전체(기존 계획 승인 화면)로 간다. 승인하고 돌아오면 바뀐 단계가 보이도록 상세는 화면에 올 때마다 다시 읽는다. 상세에서 바로 승인하는 방식은 승인과 반려 처리가 두 군데로 복사되어 고르지 않았다.
- **문서 반영:** 노션 PRD와 `docs/prd.md`의 F21에 "계획이 승인 대기면 계획 승인 화면으로 가는 버튼이 있음 (2026.12.16 민수 결정)"을 더했다.
- **PlanSummary 타입:** 상세 응답의 `pastPlans`용으로 0장 모양대로 만들었다. 화면에는 아직 쓰지 않는다. (`app/src/types/plan.ts`)
- **뒤로 가기 줄:** 상세에 `withBackButton`을 붙였다. (`app/app/_layout.tsx`)
- **검수 선택 항목, 그대로 둠:**
  - 상세 주소에 `userId`가 없으면 `NaN`으로 서버를 부른다. 목록에서 들어오면 생기지 않는다.
  - 상세를 빨리 들어갔다 나오면 늦게 온 응답이 화면을 덮을 수 있다. 목록 화면의 `active` 처리가 상세에는 없다.
  - 다시 읽기에 실패하면 오류 문구 없이 이전 내용이 남는다.
- **확인 때 알게 된 것:** 직접 확인 5번의 "coachee1을 누른다"를 로그인 화면의 "피코칭자 1로 들어가기"로 읽기 쉬웠다. 확인 방법에는 "코치로 로그인한 뒤 목록에서 누른다"처럼 어느 화면인지 적는다.

### 함께 고친 것 (3단계와 2단계 화면, 따로 커밋)

- **계획 승인 확인창:** "승인"을 누르면 "계획을 승인할까요?" / "내일부터 기간이 시작돼요." 확인창이 먼저 뜬다. 반려 확인창과 같은 모양이다. (`app/app/(coach)/plan-approval.tsx`)
- **가입 승인 확인창:** "승인"을 누르면 "가입을 승인할까요?" / "(실명)님이 앱을 쓸 수 있게 돼요." 확인창이 먼저 뜬다. 거절 확인창과 같은 모양이다. (`app/app/(coach)/signup-approval.tsx`)
- **라이브러리 버전:** 민수가 expo, expo-router, react-native 등의 버전을 올렸다. 따로 커밋한다. (`app/package.json`, `app/package-lock.json`)

### 미룬 것

- **복기, 응원글, 지난 계획 보기:** 코치 상세에 5단계에서 붙인다.
- **화면 확인:** 큰 글자 설정과 TalkBack, VoiceOver 소리는 아이폰 Expo Go와 작은 에뮬레이터에서 직접 본다. 화면 디자인 맞추기는 6단계 점검 무렵에 한다.
- **복사된 작은 함수 정리:** `messageOf`가 두 군데 더 늘었다. 4단계 code-review 때 함께 본다.

## 4단계 code-review 후속 (2026-12-16)

- **홈 어제 기록:** 앱이 지금 계획을 읽은 뒤 기록을 한 번 더 읽어서, 두 번째 읽기가 실패하면 홈 전체가 오류가 됐다. `GET /api/plans/current`에 `yesterdayRecorded`(어제 날짜의 기록이 있는지, 단계 조건 없음)를 더해 한 번에 읽는다. 노션 API 명세와 `docs/api-spec.md` 7장을 고쳤다(민수 결정). (`{main}/plan/service/PlanService.java`, `{main}/plan/dto/CurrentPlanResponse.java`, `app/app/(coachee)/home.tsx`)
- **코치 상세 다시 읽기 실패:** 한 번 읽은 뒤 다시 읽기가 실패하면 옛 내용이 그대로 남았다. 실패하면 내용을 비우고 기존 오류 화면을 보인다. (`app/app/(coach)/coachee-detail.tsx`)
- **그대로 둔 것:** 코치 상세의 복기, 응원글, 지난 계획은 5단계. 상세 읽기 겹침 처리(`loadSeq`)가 없는 것은 그대로 둔다.
- **확인 때 알게 된 것:** 에뮬레이터 앱이 Expo CLI와 연결이 끊겨(로그 `Cannot connect to Expo CLI`) 고친 코드가 들어가지 않았다. 직접 확인 전에 `npx expo start` 터미널에서 `r`로 앱을 새로 불러온다.
