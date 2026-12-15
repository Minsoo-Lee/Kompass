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
