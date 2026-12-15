# DB 설계

PRD와 화면 설계를 기준으로 만든 PostgreSQL 테이블 설계다. 2026.11.25 확정.

작성일: 2026.11.21 / 노션에서 옮긴 날: 2026.11.27

## 1. 전체 구조 (ERD)

```mermaid
erDiagram
  users ||--o{ plans : "작성"
  users ||--o{ device_tokens : "알림 기기"
  users ||--o{ refresh_tokens : "로그인 유지"
  plans ||--|{ plan_tasks : "할 일 1~3개"
  plans ||--o{ plan_rejections : "반려 이력"
  plans ||--o{ daily_records : "날짜별 기록"
  daily_records ||--|{ task_scores : "할 일별 점수"
  plan_tasks ||--o{ task_scores : ""
  plans ||--o| reviews : "복기 1번"
  reviews ||--o| cheers : "응원글 1번"
```

- 테이블 10개. DB는 PostgreSQL 18
- 가입 거절과 탈퇴는 소프트 삭제가 아니라 사용자 행을 실제로 지운다. 그 사람의 데이터가 모두 지워지도록 외래 키는 ON DELETE CASCADE (PRD 4장 삭제 규칙, Apple 계정 삭제 요구, 개인정보 파기)

## 2. 공통 규칙

- 날짜(DATE): 기록일, 시작일, 종료일은 한국 시간(Asia/Seoul) 기준 날짜로 저장. "오늘"은 서버가 한국 시각으로 계산
- 시각(TIMESTAMPTZ): DB와 서버 시간대를 Asia/Seoul로 맞춘다. 조회하면 한국 시각으로 보인다 (PostgreSQL은 내부에서 UTC로 보관)
- 글자 수 제한은 컬럼 길이와 서버 검증 둘 다에 둔다 (PRD 3장)
- 기본 키는 모두 BIGINT GENERATED ALWAYS AS IDENTITY
- 상태 값은 VARCHAR + CHECK로 저장. 자바에서는 `@Enumerated(EnumType.STRING)`

### 공통 컬럼과 삭제 방식

| 자바 상위 클래스 | 컬럼 | 쓰는 테이블 | 삭제 방식 |
| --- | --- | --- | --- |
| TimeBaseEntity | created_at, updated_at | device_tokens, refresh_tokens | 행을 바로 지움 |
| SoftDeleteEntity (TimeBaseEntity 상속) | created_at, updated_at, deleted_at | 나머지 8개 테이블 | 평소: deleted_at에 시각을 넣는 소프트 삭제<br>가입 거절, 탈퇴: 사용자 행을 실제로 지움 (CASCADE) |

- 공통 컬럼은 아래 표에 따로 적지 않아도 모든 테이블에 있다
- 소프트 삭제하는 테이블의 UNIQUE는 `WHERE deleted_at IS NULL` 조건을 단 부분 인덱스로 만든다. 지운 행 때문에 새 행이 막히지 않게 하기 위해서다 (예: 반려 뒤 할 일을 바꿀 때 plan_tasks의 UNIQUE(plan_id, position))

### 삭제 방식을 이렇게 정한 이유

1. **소프트 삭제:** 모든 테이블에 삭제 시각을 두고, 모든 엔티티가 공통 상위 클래스를 상속한다 (민수 결정)
2. **가입 거절과 탈퇴는 실제 삭제:**
   - PRD 4장 삭제 규칙이 "그 사람의 데이터를 모두 지운다"이다
   - Apple은 앱에서 탈퇴하면 계정과 관련 데이터를 실제로 지우도록 요구한다
   - 개인정보보호법은 쓸 목적이 끝난 개인정보(실명 등)를 파기하도록 한다
   - 거절된 사람이 같은 소셜 계정으로 다시 가입할 수 있어야 한다
3. **device_tokens와 refresh_tokens는 소프트 삭제 없이 바로 삭제:**
   - 로그인, 로그아웃, 토큰 회전마다 행이 추가되고 지워지는 데이터다. 지운 행을 남기면 테이블만 계속 커진다
   - 지운 토큰은 다시 볼 일이 없다
   - 더 쓸 수 없는 토큰(특히 리프레시 토큰 해시)을 남겨 두면 보안상 좋지 않다
   - 그래서 이 둘은 deleted_at이 없는 TimeBaseEntity만 상속한다

## 3. 테이블

### users (사용자)

| 컬럼 | 타입 | 설명 |
| --- | --- | --- |
| id | BIGINT PK | |
| role | VARCHAR(20) CHECK ('COACH', 'COACHEE') | 코치는 민수가 DB에서 직접 지정. 가입하면 항상 COACHEE |
| status | VARCHAR(20) CHECK ('NAME_REQUIRED', 'PENDING', 'ACTIVE') | NAME_REQUIRED: 소셜 로그인만 한 상태<br>PENDING: 실명 입력, 가입 승인 대기<br>ACTIVE: 승인됨. 거절하면 행 삭제 |
| real_name | VARCHAR(20) NULL | 실명. NAME_REQUIRED일 때만 NULL |
| provider | VARCHAR(20) CHECK ('KAKAO', 'GOOGLE', 'APPLE') | 가입한 소셜 로그인 |
| provider_user_id | VARCHAR(255) | 소셜 서비스가 주는 사용자 식별값. UNIQUE(provider, provider_user_id) |
| name_created_at | TIMESTAMPTZ NULL | 실명을 제출한 시각(가입 요청 시각). NAME_REQUIRED일 때만 NULL |
| approved_at | TIMESTAMPTZ NULL | 가입 승인 시각 |
| apple_refresh_token | TEXT NULL | Apple 로그인 사용자만 있음. 탈퇴와 가입 거절 때 Apple 토큰 철회에 씀. 다시 Apple로 보내야 해서 해시가 아니라 암호화해 저장. 암호화 키는 서버 환경 변수에 둠 |

### plans (계획)

| 컬럼 | 타입 | 설명 |
| --- | --- | --- |
| id | BIGINT PK | |
| user_id | BIGINT FK → users | 계획을 쓴 피코칭자 |
| goal | VARCHAR(100) | 목표 한 문장 |
| duration_weeks | SMALLINT | 4, 12, 20 중 하나. 일 수는 ×7 (PRD 4장) |
| status | VARCHAR(20) CHECK ('PENDING', 'REJECTED', 'APPROVED', 'STOPPED', 'REVIEWED', 'COMPLETED') | 아래 "계획 단계는 어떻게 아나" 참고 |
| approved_at | TIMESTAMPTZ NULL | 계획 승인 시각 |
| start_date | DATE NULL | 승인 다음 날. 승인할 때 정함 |
| end_date | DATE NULL | start_date + (7 × 주 수) − 1일 |
| stopped_at | TIMESTAMPTZ NULL | 중단한 시각 |

**계획 단계는 어떻게 아나**

PRD의 진행 단계 8개 중 날짜가 지나면 저절로 바뀌는 3개(승인됨, 진행 중, 복기 대기)는 저장하지 않고 날짜로 계산한다. 자정마다 상태를 바꾸는 스케줄러가 필요 없고, 상태가 어긋날 일도 없다.

| PRD 단계 | status | 날짜 조건 |
| --- | --- | --- |
| 승인 대기 | PENDING | |
| 반려됨 | REJECTED | |
| 승인됨 | APPROVED | 오늘 < start_date |
| 진행 중 | APPROVED | start_date ≤ 오늘 ≤ end_date |
| 복기 대기 | APPROVED | 오늘 > end_date |
| 응원 대기 | REVIEWED | |
| 완료 | COMPLETED | |
| 중단됨 | STOPPED | |

- "계획은 한 번에 하나만": status가 PENDING, REJECTED, APPROVED, REVIEWED인 계획이 있으면 새 계획을 만들지 못한다. 서비스 코드에서 검사한다
- 반려 뒤 재제출은 같은 행의 goal, duration_weeks, 할 일을 고치고 status를 PENDING으로 돌린다

### plan_tasks (매일 할 일)

| 컬럼 | 타입 | 설명 |
| --- | --- | --- |
| id | BIGINT PK | |
| plan_id | BIGINT FK → plans | |
| position | SMALLINT | 1\~3. UNIQUE(plan_id, position) |
| title | VARCHAR(30) | 할 일 이름 |

### plan_rejections (반려 이력)

| 컬럼 | 타입 | 설명 |
| --- | --- | --- |
| id | BIGINT PK | |
| plan_id | BIGINT FK → plans | |
| reason | VARCHAR(300) | 반려 이유 |

- 가장 최근 것이 피코칭자 화면에 보이는 이유다. 이전 이유도 남긴다 (F10)

### daily_records (날짜별 기록)

| 컬럼 | 타입 | 설명 |
| --- | --- | --- |
| id | BIGINT PK | |
| plan_id | BIGINT FK → plans | |
| record_date | DATE | UNIQUE(plan_id, record_date). 오늘과 어제만 쓰고 고칠 수 있음 (F15, 서비스에서 검사) |
| comment | VARCHAR(300) | 하루 한마디. 필수, 1\~300자 (2026.12.15 민수 결정, V4 마이그레이션으로 NOT NULL) |

- 기록이 없는 날은 행을 만들지 않는다. 화면의 "기록 없음"은 행이 없는 날이다 (PRD 4장 빈 날)

### task_scores (할 일별 점수)

| 컬럼 | 타입 | 설명 |
| --- | --- | --- |
| id | BIGINT PK | |
| daily_record_id | BIGINT FK → daily_records | |
| plan_task_id | BIGINT FK → plan_tasks | UNIQUE(daily_record_id, plan_task_id) |
| score | SMALLINT | 0\~10. CHECK (score BETWEEN 0 AND 10) |

- 하루 기록을 저장할 때 그 계획의 할 일 점수가 모두 있어야 한다 (F13). 서비스에서 검사하고, daily_records와 task_scores를 한 트랜잭션으로 저장한다

### reviews (복기)

| 컬럼 | 타입 | 설명 |
| --- | --- | --- |
| id | BIGINT PK | |
| plan_id | BIGINT FK → plans, UNIQUE | 계획마다 한 번 |
| content | VARCHAR(2000) | 제출 후 고칠 수 없음 |

### cheers (응원글)

| 컬럼 | 타입 | 설명 |
| --- | --- | --- |
| id | BIGINT PK | |
| review_id | BIGINT FK → reviews, UNIQUE | 복기마다 한 번 |
| content | VARCHAR(2000) | 제출 후 고칠 수 없음 |

### device_tokens (알림 받을 기기)

| 컬럼 | 타입 | 설명 |
| --- | --- | --- |
| id | BIGINT PK | |
| user_id | BIGINT FK → users | 한 사람이 기기 여러 대를 쓸 수 있음 |
| expo_push_token | VARCHAR(255) UNIQUE | Expo 푸시 토큰 |
| platform | VARCHAR(20) CHECK ('IOS', 'ANDROID') | |

- 로그아웃하면 그 기기 행을 바로 지운다 (소프트 삭제 없음)

### refresh_tokens (로그인 유지)

| 컬럼 | 타입 | 설명 |
| --- | --- | --- |
| id | BIGINT PK | |
| user_id | BIGINT FK → users | |
| token_hash | CHAR(64) UNIQUE | 리프레시 토큰 자체가 아니라 SHA-256 해시만 저장 |
| expires_at | TIMESTAMPTZ | |

- PostgreSQL에만 둔다. Redis는 쓰지 않는다. 사용자가 크게 늘면 토큰 저장 부분만 Redis로 옮길 수 있게 인터페이스로 분리해 둔다
- 한 번 로그인하면 계속 유지되게(F1) 액세스 토큰 30분, 리프레시 토큰 30일
- 리프레시할 때마다 새 토큰을 발급하고 이전 행은 바로 지운다 (회전)
- 만료된 행은 하루 한 번 스케줄러로 지운다
- 소프트 삭제 없음

## 4. 확정한 것 (2026.11.25)

1. **계획 단계 계산:** 승인됨, 진행 중, 복기 대기는 저장하지 않고 날짜로 계산한다
2. **Apple 탈퇴 처리:** Apple 로그인을 쓰는 앱은 계정을 지울 때 Apple `/auth/revoke`로 토큰을 철회해야 하고, 그러려면 리프레시 토큰이나 액세스 토큰이 필요하다
   - 가입할 때 앱이 받은 인가 코드를 서버가 Apple `/auth/token`에서 리프레시 토큰으로 바꿔 `users.apple_refresh_token`에 암호화해 저장한다
   - 탈퇴와 가입 거절 때 Apple 토큰을 먼저 철회한 뒤 행을 지운다
   - 철회가 실패해도 삭제는 진행하고 실패만 로그에 남긴다
   - Apple 로그인은 배포 준비 단계(개발 8단계)에서 붙인다. 컬럼은 처음부터 만들어 둔다
3. **코치 표시:** 코치가 1명이라 cheers, plan_rejections에 쓴 사람(coach_id)을 두지 않는다. 코치가 늘면 그때 컬럼을 추가한다
