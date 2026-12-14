# 3단계 기능 메모

## 3-1 (2026-12-14)

경로 앞부분 `backend/src/main/java/com/kompass/`는 `{main}`, `backend/src/test/java/com/kompass/`는 `{test}`로 줄인다.

### 정한 것

문서와 다르게 만든 것: 없음

문서에 없어 새로 정한 것:

- **할 일 칸 오류 이름:** 목록 안의 칸 오류는 0부터 센 번호를 붙여 `tasks[1]`처럼 적는다(민수 결정, 1단계에서 미룬 항목). Spring 기본 이름이 이 모양이라 따로 바꾸지 않는다. (`{main}/plan/dto/CreatePlanRequest.java`, `{test}/plan/PlanApiTest.java`)
- **검증 사유 문구:** 할 일 한 칸 "1~30자로 적어 주세요", 할 일 개수 "할 일을 1~3개 적어 주세요", 기간 "4주, 12주, 20주 중에서 골라 주세요"(민수 확인). 목표는 api-spec 예시 그대로다. (`CreatePlanRequest.java`)
- **보이지 않는 글자:** 목표와 할 일도 실명처럼 막는다. 400 `VALIDATION_ERROR`, 사유 "보이지 않는 글자는 쓸 수 없어요"(민수 결정). 규칙은 `Texts` 한 곳에 두고 실명과 함께 쓴다. 목표와 할 일 가운데의 줄바꿈도 막힌다. (`{main}/global/util/Texts.java`, `{main}/user/dto/UpdateNameRequest.java`)
- **이모지 허용:** 목표와 할 일에서만 이모지에 쓰이는 잇기 글자(U+200D)와 태그 글자(U+E0020~U+E007F)를 허용한다(민수 결정). 🏃‍♂️, 가족 이모지, 잉글랜드 깃발을 쓰기 위해서다. 실명은 계속 막는다. 이 글자로 시작하는 글(이 글자뿐인 글 포함)은 막는다. (`Texts.java`)
- **노션 반영:** 위 두 규칙을 노션 API 명세 0장 "기본"에 적었다(2026.12.14). `docs/api-spec.md`는 민수가 갱신한다.
- **"계획이 있다"의 기준:** 지우지 않은 계획 중 status가 PENDING, REJECTED, APPROVED, REVIEWED인 것이 있으면 409 `PLAN_ALREADY_EXISTS`다(db-design 기준, api-spec 5장과 결과 같음). (`{main}/plan/service/PlanService.java`)
- **동시 제출:** 사용자 행에 `FOR NO KEY UPDATE`를 걸어 같은 사람의 제출을 차례로 처리한다. 토큰 처리의 `FOR KEY SHARE`는 막지 않고, 이를 테스트로 지킨다. (`{main}/user/repository/UserRepository.java`, `{test}/plan/service/PlanServiceTest.java`)
- **잠글 사용자가 없을 때:** 토큰 확인 뒤 탈퇴로 지워진 사용자는 401 `UNAUTHORIZED`다. 2단계 탈퇴 동작과 맞췄다. (`PlanService.java`)
- **phase와 응답 모양:** phase는 `PlanPhase.of` 한 곳, Plan 응답은 `PlanResponseAssembler` 한 곳에서 만든다. dayNumber는 IN_PROGRESS일 때만 주고 시작일이 1일째다. (`{main}/plan/domain/PlanPhase.java`, `{main}/plan/service/PlanResponseAssembler.java`)
- **기간 값:** `durationWeeks`에 `4.5`나 `"12"`를 보내면 서버가 숫자로 바꿔 받는다. 서버는 그대로 두고, 앱에서 4주, 12주, 20주 버튼으로만 고르게 한다(민수 결정, 3-6).

### 미룬 것

- **기록 일수:** recordedDays는 지금 0이다. 기록을 만드는 4단계에서 채운다. (`PlanResponseAssembler.java`)
- **복기와 응원글:** review와 cheer는 지금 null이다. 5단계에서 채운다. (`PlanResponseAssembler.java`)
- **N4 알림(계획 제출):** 6단계에서 붙인다. (`PlanService.java`)
- **기간 버튼:** 3-6 계획 작성 화면에서 만든다.
- **글자 수 단위:** UTF-16으로 센다. 🏃‍♂️는 5자다. 2단계에서 미룬 항목과 같고, 민수 결정을 기다린다.
- **짝이 없는 서로게이트와 미할당 글자:** 보이지 않는 글자 검사를 통과한다. 1단계부터 같은 동작이다. 출시 전 확인 목록에 넣을지 민수 결정을 기다린다.

## 3-2 (2026-12-14)

### 정한 것

문서와 다르게 만든 것: 없음

문서에 없어 새로 정한 것:

- **정렬:** `GET /api/plans/current`의 "가장 최근 계획"과 `GET /api/plans`의 "최근 순"은 만든 시각(createdAt) 내림차순, 같으면 id 내림차순이다(민수 결정). 시작일은 승인 전에 비어 있어 current에 쓸 수 없고, 계획은 한 번에 하나라 지난 계획에서는 만든 순서와 시작 순서가 같다. id는 순서가 요청마다 바뀌지 않게 하려고 붙였다. (`{main}/plan/repository/PlanRepository.java`)
- **지운 계획:** 소프트 삭제한 계획은 코치에게도 404 `NOT_FOUND`다(민수 결정). 다른 곳에서도 지운 행은 없는 것으로 치기 때문이다. 지금은 계획을 지우는 기능이 없고, 탈퇴와 가입 거절은 행을 실제로 지운다. (`{main}/plan/service/PlanService.java`)
- **본인 또는 코치 확인:** 주소별 역할은 기존 SecurityConfig가 막고(current와 목록은 COACHEE, 단건은 COACHEE와 COACH), 본인 계획인지는 서비스에서 확인해 아니면 404다. (`PlanService.java`)
- **응답 모양:** PlanSummary와 current 응답은 새 record로 만들고, PlanSummary도 `PlanResponseAssembler`에서 만든다. (`{main}/plan/dto/PlanSummaryResponse.java`, `{main}/plan/dto/CurrentPlanResponse.java`, `{main}/plan/service/PlanResponseAssembler.java`)
- **지난 계획 범위:** status COMPLETED, STOPPED만 목록에 넣는다(`PlanStatus.FINISHED`). 복기 대기와 응원 대기는 홈(current)에서 보인다. (`{main}/plan/domain/PlanStatus.java`)

### 미룬 것

- **오늘 기록 여부:** `todayRecorded`는 지금 늘 false다. 기록을 만드는 4단계에서 채운다. (`PlanService.java`)
- **목록의 기록 일수 쿼리:** 지난 계획 목록은 계획마다 recordedDays를 따로 센다. 4단계에서 기록 일수를 채우면 계획 수만큼 쿼리가 늘어난다. 지난 계획이 적어 지금은 그대로 둔다. (`PlanResponseAssembler.java`)
- **지난 계획 화면:** 이 API를 쓰는 앱 화면은 5단계에서 만든다.

## 3-3 (2026-12-14)

### 정한 것

문서와 다르게 만든 것: 없음

문서에 없어 새로 정한 것:

- **제출 시각 칸 추가:** api-spec 6장의 `submittedAt`(마지막으로 제출한 시각)을 담을 칸이 db-design에 없어 `plans.submitted_at TIMESTAMPTZ NOT NULL`을 추가했다(민수 결정). 재제출은 같은 행을 고치므로 `created_at`으로는 알 수 없다. 작성할 때 채우고, 이미 있던 행은 `created_at`으로 채웠다. 노션 db-design 반영은 민수가 한다. (`backend/src/main/resources/db/migration/V3__plans_submitted_at.sql`, `{main}/plan/domain/Plan.java`, `{test}/global/db/InitMigrationTest.java`)
- **대기 목록 순서:** `submitted_at` 오름차순, 같으면 id 오름차순. 계획 수와 상관없이 쿼리 4번(계획, 할 일, 반려 여부, 사용자)으로 만든다. (`{main}/plan/service/PlanService.java`, `{main}/plan/dto/PendingPlanResponse.java`)
- **resubmitted 기준:** 지우지 않은 `plan_rejections` 행이 하나라도 있으면 true다(민수 결정). (`{main}/plan/repository/PlanRejectionRepository.java`)
- **승인한 날:** `OffsetDateTime.now(clock)`의 날짜(한국)를 쓴다. 한국 시각 0시 30분 승인도 테스트로 확인했다. (`Plan.java`, `{test}/plan/service/PlanServiceTest.java`)
- **승인 잠금:** 계획 행을 `FOR NO KEY UPDATE`로 잡고 상태를 확인한다. 동시 승인은 하나만 성공한다. 지운 계획은 404다(3-2 규칙). (`{main}/plan/repository/PlanRepository.java`)

### 미룬 것

- **재제출 때 제출 시각:** 3-4 재제출에서 `submitted_at`을 다시 채운다. 반려와 재제출도 `PlanRepository.lockById`로 같은 계획 행을 잡아야 하고, 사용자 행도 잡으면 사용자 다음 계획 순서로 잡는다. (`PlanService.java`)
- **N3 알림(계획 승인):** 6단계에서 붙인다. (`PlanService.java`)
- **대기 목록 앱 화면:** 3-7에서 만든다.

## 3-4 (2026-12-14)

### 정한 것

문서와 다르게 만든 것: 없음

문서에 없어 새로 정한 것:

- **반려 사유 검증:** 앞뒤 공백을 지운 뒤 1~300자다. 문구는 "1~300자로 적어 주세요"(민수 결정). 보이지 않는 글자는 목표처럼 막고 문구는 "보이지 않는 글자는 쓸 수 없어요"다. 이모지 잇기 글자와 태그 글자는 허용한다. 여러 줄로 쓸 수 있게 줄바꿈(`\n`)만 더 허용하고 `\r`과 탭은 막는다(민수 결정). 실명과 목표 규칙은 그대로다. (`{main}/global/util/Texts.java`의 `MULTILINE_VISIBLE_OR_EMOJI`, `{main}/plan/dto/RejectPlanRequest.java`)
- **재제출 본문:** `CreatePlanRequest`를 그대로 쓴다. 검증과 사유 문구가 작성과 같다. 응답은 200이다(고치는 것이라서). (`{main}/plan/controller/PlanController.java`)
- **남의 계획에 재제출:** 404 `NOT_FOUND`다(3-2 조회 규칙과 같음). (`{main}/plan/service/PlanService.java`)
- **잠금:** 반려와 재제출은 `PlanRepository.lockById`로 계획 행만 잡는다. 재제출은 새 계획을 만들지 않으므로 사용자 행은 잡지 않는다. (`PlanService.java`)
- **할 일 바꾸기 순서:** 예전 할 일을 소프트 삭제하고 `flush()`한 뒤 새 할 일을 position 1부터 저장한다. 새 할 일은 IDENTITY라 바로 INSERT되므로, 먼저 flush하지 않으면 부분 UNIQUE(plan_id, position)에 걸린다. 3개를 3개로 바꾸는 테스트로 확인했다. (`PlanService.java`, `{test}/plan/PlanApiTest.java`)
- **재제출 뒤 rejections:** phase가 PENDING이어도 예전 반려 사유가 응답에 남는다. "반려 이력은 그대로 남긴다"(api-spec 5장, F10)를 따른 것이다. 지금 반려됐는지는 phase로 본다. (`{main}/plan/service/PlanResponseAssembler.java`)

### 미룬 것

- **N3(계획 반려), N4(재제출) 알림:** 6단계에서 붙인다. (`PlanService.java`)
- **PENDING일 때 예전 반려 사유 표시:** 앱 화면에서 보여 줄지 3-6, 3-7에서 정한다.
- **동시 반려와 재제출:** 같은 행 잠금을 쓰는 것만 확인했고 실제로 겹치게 돌리는 테스트는 없다. 승인의 동시성 테스트만 있다. (`{test}/plan/service/PlanServiceTest.java`)

## 3-5 (2026-12-14)

### 정한 것

문서와 다르게 만든 것: 없음

문서에 없어 새로 정한 것:

- **요청 본문:** 없다(명세대로). 응답은 200 Plan(phase STOPPED)이다. (`{main}/plan/controller/PlanController.java`)
- **잠금:** `PlanRepository.lockById`로 계획 행만 잡는다. 새 계획을 만들지 않으므로 사용자 행은 잡지 않는다(3-4 재제출과 같음). (`{main}/plan/service/PlanService.java`)
- **남의 계획, 지운 계획, 없는 계획:** 404 `NOT_FOUND`다(3-2 규칙). (`PlanService.java`)
- **중단할 수 있는 때:** phase가 IN_PROGRESS일 때만이다. 시작일 당일과 종료일 당일도 포함한다. 나머지 phase는 모두 409 `PLAN_NOT_STOPPABLE`이다. phase는 기존 `plan.phase(today)` 한 곳으로 판단한다. (`PlanService.java`, `{main}/plan/domain/Plan.java`)
- **중단 시각:** `OffsetDateTime.now(clock)`을 한 번 구해 phase 판단과 `stopped_at`에 함께 쓴다. (`PlanService.java`)
- **중단한 계획의 dayNumber:** null이다. api-spec에 "진행 중일 때만 값"이라고 적혀 있다. (`{main}/plan/service/PlanResponseAssembler.java`)

### 미룬 것

- **동시 중단:** 같은 `lockById`를 쓰는 것만 확인했다. 실제로 겹치게 돌리는 테스트는 없다. (`{test}/plan/service/PlanServiceTest.java`)
- **중단 확인 화면:** "한 번 더 확인"은 3-6 앱 홈에서 만든다.
