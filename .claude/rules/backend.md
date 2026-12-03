---
paths:
  - "backend/**"
---

# 백엔드 규칙

## 구조

- 패키지는 기능별로 나눈다: `global`, `auth`, `user`, `plan`, `record`, `review`, `coachee`, `notification` (`docs/architecture.md` 4장)
- 기능 패키지 안은 `controller`, `service`, `repository`, `domain`, `dto`로 나눈다
- 요청과 응답 DTO는 Java record로 만든다. 엔티티를 API 응답으로 그대로 내보내지 않는다
- 계획 단계(phase) 계산은 `plan` 패키지의 한 곳에서만 한다. 다른 곳은 그것을 불러 쓴다

## 엔티티와 삭제

- device_tokens, refresh_tokens 엔티티는 `TimeBaseEntity`(created_at, updated_at)를 상속하고 행을 바로 지운다
- 나머지 엔티티는 `SoftDeleteEntity`(TimeBaseEntity + deleted_at)를 상속한다. 평소 삭제는 deleted_at을 채운다
- 가입 거절과 탈퇴는 사용자 행을 실제로 지운다. 관련 데이터는 DB의 ON DELETE CASCADE로 지워진다
- 조회할 때는 deleted_at이 NULL인 행만 본다

## DB

- 테이블과 인덱스는 Flyway SQL 파일로만 만든다: `src/main/resources/db/migration/V{번호}__{설명}.sql`
- 이미 커밋한 마이그레이션 파일은 고치지 않는다. 바꿀 것이 있으면 새 번호의 파일을 만든다
- JPA는 `ddl-auto: validate`로 둔다
- 로컬 전용 테스트 계정은 local 프로필에서만 읽는 별도 위치의 마이그레이션으로 넣는다
- 타입: 시각은 TIMESTAMPTZ(자바 `OffsetDateTime`), 날짜는 DATE(`LocalDate`), 상태 값은 VARCHAR + CHECK(자바 enum, `EnumType.STRING`)
- 소프트 삭제하는 테이블의 UNIQUE는 `WHERE deleted_at IS NULL` 부분 인덱스로 만든다
- 서버(JVM)와 DB 연결의 시간대는 Asia/Seoul로 맞춘다

## API

- 주소, 필드 이름, 응답 코드, 에러 코드는 `docs/api-spec.md` 그대로 만든다
- 에러 응답은 `{ code, message, fieldErrors }` 형식 하나로 통일하고, 전역 예외 처리기에서 만든다
- 입력 검증은 Bean Validation으로 한다. 글자 수는 앞뒤 공백을 지운 뒤 센다
- 입력 검증마다 `fieldErrors[].reason`에 나갈 한국어 문구를 붙인다 (예: "1~100자로 적어 주세요")
- `fieldErrors`는 모든 에러 응답에 보내고, 칸 오류가 없으면 `[]`다. 깨진 JSON, 405, 415도 `VALIDATION_ERROR`로 답한다
- 다른 피코칭자의 계획에 접근하면 404 `NOT_FOUND`로 답한다
- 날짜는 `"2026-11-25"`, 시각은 `"2026-11-25T21:30:00+09:00"` 형식으로 내보낸다

## 보안

- Spring Security는 세션을 쓰지 않는다(STATELESS). 요청마다 JWT 필터가 액세스 토큰을 확인한다
- 권한 규칙(공개, 로그인, 피코칭자, 코치)은 보안 설정 한 곳에 모은다
- 리프레시 토큰은 원문이 아니라 SHA-256 해시만 저장한다. 갱신할 때마다 새 토큰을 주고 이전 행을 지운다
- 가입 승인 전 사용자는 내 정보 조회, 실명 입력, 알림 기기 등록, 토큰 갱신만 할 수 있다

## 알림

- 알림은 트랜잭션이 커밋된 뒤에 보낸다 (`@TransactionalEventListener(phase = AFTER_COMMIT)`)
- 알림 보내기가 실패해도 원래 API는 성공으로 처리하고, 실패만 로그에 남긴다

## 테스트

- 기능마다 서비스 테스트와 API 통합 테스트(MockMvc)를 쓴다
- DB가 필요한 테스트는 Testcontainers의 PostgreSQL 18로 돌린다. H2는 쓰지 않는다
- 날짜가 걸린 로직은 고정된 `Clock`으로 시험한다 (승인 다음 날 시작, 종료일, 오늘과 어제만 기록 등)
- 에러 경우도 시험한다: 권한 없음, 남의 계획, 잘못된 단계, 글자 수 초과
