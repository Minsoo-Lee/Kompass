# 3단계: 처음 계획과 달라진 것

정리한 날짜: 2026-12-15

비교한 커밋: `8907273`(3-1), `5bac648`(3-2), `d7008b3`(3-3), `a1a6c0c`(3-4), `2628c22`(3-5), `521cbac`(3-6), `a86faff`(3-7), 코드 리뷰 후속 `92b22f7`.
주소, 필드 이름, 에러 코드, 글자 수 제한은 문서와 같다. 기능마다 자세한 내용은 `changes/stage-3-notes.md`에 있다.

경로 앞부분 `backend/src/main/java/com/kompass/`는 `{main}`, `backend/src/test/java/com/kompass/`는 `{test}`로 줄인다.

## 1. 문서와 다르게 만든 것

없음.

이 단계에서 `docs/`, `CLAUDE.md`, `.claude/rules/`는 고치지 않았다. 문서에 더할 것은 아래 "민수가 정해야 할 것"에 모았다.

## 2. 문서에 없어서 새로 정한 것

### DB (3-3)

- **제출 시각 칸:** api-spec 6장의 `submittedAt`을 담을 칸이 db-design에 없어 `plans.submitted_at TIMESTAMPTZ NOT NULL`을 더했다(민수 결정). 재제출은 같은 행을 고치므로 `created_at`으로는 알 수 없다. 이미 있던 행은 `created_at`으로 채웠다. (`backend/src/main/resources/db/migration/V3__plans_submitted_at.sql`, `{main}/plan/domain/Plan.java`)

### 입력 검증 (3-1, 3-4)

- **할 일 칸 오류 이름:** 0부터 센 번호로 `tasks[1]`처럼 적는다(민수 결정, 1단계에서 미룬 항목). Spring 기본 이름 그대로다. (`{main}/plan/dto/CreatePlanRequest.java`)
- **사유 문구:** 할 일 한 칸 "1~30자로 적어 주세요", 개수 "할 일을 1~3개 적어 주세요", 기간 "4주, 12주, 20주 중에서 골라 주세요", 반려 사유 "1~300자로 적어 주세요"(민수 확인). (`CreatePlanRequest.java`, `{main}/plan/dto/RejectPlanRequest.java`)
- **보이지 않는 글자:** 목표, 할 일, 반려 사유도 실명처럼 막는다. 사유 "보이지 않는 글자는 쓸 수 없어요"(민수 결정). 규칙은 `Texts` 한 곳에 있다. (`{main}/global/util/Texts.java`)
- **이모지 허용:** 목표, 할 일, 반려 사유에서만 이모지 잇기 글자(U+200D)와 태그 글자(U+E0020~U+E007F)를 허용한다. 이 글자로 시작하는 글은 막는다. 실명은 계속 막는다(민수 결정). (`Texts.java`)
- **반려 사유 줄바꿈:** `\n`만 허용하고 `\r`과 탭은 막는다(민수 결정). (`Texts.java`의 `MULTILINE_VISIBLE_OR_EMOJI`)
- **기간 값:** `4.5`나 `"12"`는 서버가 숫자로 바꿔 받는다. 서버는 그대로 두고 앱에서 4/12/20주 버튼으로만 고른다(민수 결정). (`app/app/(coachee)/plan-edit.tsx`)

### 계획 규칙과 응답 (3-1, 3-2, 3-5)

- **"계획이 있다"의 기준:** 지우지 않은 계획 중 PENDING, REJECTED, APPROVED, REVIEWED가 있으면 409 `PLAN_ALREADY_EXISTS`다. (`{main}/plan/service/PlanService.java`)
- **phase와 응답 모양:** phase는 `PlanPhase.of`, Plan 응답과 PlanSummary는 `PlanResponseAssembler` 한 곳에서 만든다. dayNumber는 IN_PROGRESS일 때만 주고 시작일이 1일째다. 중단한 계획은 null이다. (`{main}/plan/domain/PlanPhase.java`, `{main}/plan/service/PlanResponseAssembler.java`)
- **정렬:** current와 지난 계획 목록은 createdAt 내림차순, 같으면 id 내림차순이다(민수 결정). 승인 대기 목록은 `submitted_at` 오름차순, 같으면 id 오름차순이다. (`{main}/plan/repository/PlanRepository.java`)
- **지난 계획 범위:** COMPLETED, STOPPED만 목록에 넣는다. (`{main}/plan/domain/PlanStatus.java`)
- **지운 계획, 남의 계획:** 소프트 삭제한 계획은 코치에게도 404다(민수 결정). 남의 계획 조회, 재제출, 중단도 404다. (`PlanService.java`)
- **resubmitted 기준:** 지우지 않은 반려 이력이 하나라도 있으면 true다(민수 결정). (`{main}/plan/repository/PlanRejectionRepository.java`)
- **재제출:** 본문은 `CreatePlanRequest`를 그대로 쓰고 응답은 200이다. 예전 할 일을 소프트 삭제하고 flush한 뒤 새로 저장한다. 재제출 뒤에도 예전 반려 사유는 응답에 남는다. (`{main}/plan/controller/PlanController.java`, `PlanService.java`)
- **중단할 수 있는 때:** IN_PROGRESS일 때만, 시작일과 종료일 당일 포함. 나머지는 409 `PLAN_NOT_STOPPABLE`이다. (`PlanService.java`)
- **승인 대기 목록에서 지워진 사용자:** 목록을 읽는 사이 피코칭자가 탈퇴하거나 가입 거절되면 그 계획은 뺀다(코드 리뷰 후속, 민수 결정). (`PlanService.java`, `{test}/plan/service/PlanServiceTest.java`)

### 동시성과 시간 (3-1, 3-3~3-5)

- **동시 제출:** 사용자 행에 `FOR NO KEY UPDATE`를 걸어 같은 사람의 제출을 차례로 처리한다. 토큰 처리의 `FOR KEY SHARE`는 막지 않는다. 잠글 사용자가 없으면 401 `UNAUTHORIZED`다. (`{main}/user/repository/UserRepository.java`)
- **승인, 반려, 재제출, 중단:** `PlanRepository.lockById`로 계획 행만 잡는다. 동시 승인은 하나만 성공한다. (`PlanRepository.java`)
- **승인한 날과 중단 시각:** `OffsetDateTime.now(clock)`의 한국 날짜를 쓴다. 0시 30분 승인도 테스트로 확인했다. (`Plan.java`, `PlanService.java`)

### 앱 (3-6, 3-7)

- **홈 카드 9가지:** api-spec 5장 표의 IN_PROGRESS를 todayRecorded로 나눠 "오늘 기록하기"와 "오늘 기록 완료"로 만들었다(민수 결정). (`app/app/(coachee)/home.tsx`)
- **예전 반려 사유:** 승인 대기 카드와 코치 승인 화면에는 보이지 않는다. 반려됨 카드와 고치기 화면에서만 보인다(민수 결정). (`home.tsx`, `plan-edit.tsx`, `app/app/(coach)/plan-approval.tsx`)
- **중단:** 진행 중 카드에만 버튼이 있고 확인 창을 거친다. (`home.tsx`)
- **작성과 고치기 한 화면:** 경로에 `planId`가 있으면 고치기(PUT)다. 빈 할 일 칸이 있으면 제출이 안 된다. (`plan-edit.tsx`)
- **홈 다시 읽기:** 들어올 때, 앱이 다시 앞으로 올 때, 당길 때 읽는다(민수 결정). 늦게 온 옛 응답은 버린다. (`home.tsx`, `app/src/components/Screen.tsx`)
- **코치 승인 화면 들어가는 길:** 코치 첫 화면에 "계획 승인 대기 N명" 버튼을 두었다(민수 결정). 돌아올 때마다 대기 목록을 받아 수를 센다. (`app/app/(coach)/coachees.tsx`)
- **반려 사유 입력:** 카드 안에 칸이 열리고 한 번에 한 카드만 열린다. 비거나 공백뿐이면 보낼 수 없다. 409 `PLAN_NOT_PENDING`, 404면 목록을 다시 읽는다. (`plan-approval.tsx`)
- **화면 문구:** 카드와 버튼 문구는 모두 임시다. (`home.tsx`, `plan-edit.tsx`, `plan-approval.tsx`, `coachees.tsx`)

## 3. 나중 단계로 미룬 것

- **4단계:** recordedDays(지금 0), todayRecorded(지금 false)를 채운다. 지난 계획 목록의 기록 일수 쿼리가 계획 수만큼 늘어나는 것은 그때 본다. F20 피코칭자 목록 뱃지를 만들고, 첫 화면 "계획 승인 대기" 버튼을 남길지 정한다. (`PlanResponseAssembler.java`, `PlanService.java`, `coachees.tsx`)
- **4~5단계:** 진행 중, 복기 쓰기, 응원 대기, 응원글 도착 카드와 중단 버튼은 그 상태가 생기면 눈으로 확인한다. (`home.tsx`)
- **5단계:** review와 cheer(지금 null)를 채운다. 지난 계획 앱 화면을 만든다. (`PlanResponseAssembler.java`)
- **6단계:** N3(승인, 반려), N4(제출, 재제출) 알림을 붙인다. 앱이 켜진 채 N3를 받으면 홈을 다시 읽게 한다. 화면 모양과 문구를 캔버스에 맞춘다. 코치 승인 화면 오류 문구 위치(위쪽만, VoiceOver 미낭독)를 Alert로 바꿀지 그때 정한다. (`PlanService.java`, `home.tsx`, `plan-approval.tsx`)
- **테스트 보강(때 정하지 않음):** 동시 반려·재제출, 동시 중단을 실제로 겹치게 돌리는 테스트는 없다. 승인만 있다. (`{test}/plan/service/PlanServiceTest.java`)
- **눈으로 못 본 것:** 큰 글씨와 작은 화면에서 기간 버튼 줄, 코치 카드 버튼 줄, 사유 칸, 키보드 가림을 아이폰 Expo Go와 작은 에뮬레이터에서 본다. 코치 화면의 409·404도 아직 보지 않았다.
- **그대로 둔 사소한 것:** 홈의 오류 문구 두 개(다음 읽기 때 정리됨), 코치 화면에서 409 뒤 다시 읽기가 실패하면 예전 목록이 남는 것. (`home.tsx`, `plan-approval.tsx`)

## 민수가 정해야 할 것

- **문서 갱신:** `docs/db-design.md`에 `plans.submitted_at`을 더한다(3-3). 노션 API 명세 0장에 적은 보이지 않는 글자, 이모지 규칙을 `docs/api-spec.md`에 반영한다(3-1).
- **글자 수 단위:** 지금은 UTF-16으로 센다(🏃‍♂️는 5자). 2단계부터 결정을 기다린다.
- **짝이 없는 서로게이트와 미할당 글자:** 보이지 않는 글자 검사를 통과한다. 출시 전 확인 목록에 넣을지 정한다.
