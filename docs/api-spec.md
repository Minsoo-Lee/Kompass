# API 명세

PRD, 화면 설계, DB 설계를 기준으로 만든 API 명세다. 버전 1은 기본 기능만 담는다.

작성일: 2026.11.25 / 상태: 2026.11.25 확정, 2026.11.26 민수 검토 완료 / 노션에서 옮긴 날: 2026.11.27

## 0. 공통 규칙

### 기본

- 주소: `https://{도메인}/api/...` (로컬 개발은 `http://localhost:8080/api/...`)
- 요청과 응답 본문은 JSON (UTF-8)
- 운영 서버는 HTTPS만 쓴다
- 목록은 페이지 나누기 없이 전부 준다. 사용자가 적어서 필요 없다
- ID는 모두 숫자
- 글자 수는 앞뒤 공백을 지운 뒤 센다
- 실명, 목표, 할 일, 반려 사유, 하루 코멘트, 복기, 응원글에는 보이지 않는 글자(제어 글자, 폭 없는 글자, 한글 채움 글자, 줄과 문단 구분)를 쓸 수 없다. 400 `VALIDATION_ERROR`, 사유 "보이지 않는 글자는 쓸 수 없어요" (2026.12.14, 복기와 응원글은 2026.12.17)
  - 목표, 할 일, 반려 사유, 하루 코멘트, 복기, 응원글은 이모지에 쓰이는 잇기 글자(U+200D)와 태그 글자(U+E0020\~U+E007F)를 허용한다. 이 글자로 시작하는 글은 막는다
  - 반려 사유, 하루 코멘트, 복기, 응원글은 줄바꿈(`\n`)도 허용한다
- 요청은 경로 변수와 본문으로 나눠 적는다
  - 경로 변수: 주소 안의 값 (`{planId}` 등). Spring의 `@PathVariable`
  - 본문: JSON 요청 본문. Spring의 `@RequestBody`
  - 쿼리 파라미터(`?key=value`, `@RequestParam`)를 쓰는 API는 지금 없다

### 타입 표기

| 타입 | 뜻 | 예 |
| --- | --- | --- |
| `number` | 숫자 | `12` |
| `string` | 문자열 | `"김민지"` |
| `boolean` | 참, 거짓 | `true` |
| `date` | 한국 날짜 | `"2026-11-25"` |
| `datetime` | ISO-8601 시각, 한국 시간대 표시 포함 | `"2026-11-25T21:30:00+09:00"` |
| `X[]` | X의 배열 | `Task[]` |
| `X 또는 null` | 값이 없을 수 있음 | `date 또는 null` |

- "오늘"은 서버가 Asia/Seoul로 계산한다. 앱의 시계는 믿지 않는다

### 인증

- 로그인 후 모든 요청에 `Authorization: Bearer {accessToken}`
- 액세스 토큰 30분, 리프레시 토큰 30일
- 액세스 토큰이 만료되면(401 `TOKEN_EXPIRED`) 앱이 `POST /api/auth/refresh`로 새로 받고 원래 요청을 다시 보낸다
- 리프레시할 때마다 새 리프레시 토큰을 주고 이전 것은 지운다 (회전)

### 권한 표기

| 표기 | 누가 부를 수 있나 |
| --- | --- |
| 공개 | 로그인 전 누구나 |
| 로그인 | 토큰이 있는 모든 사용자 (실명 입력 전, 가입 승인 대기 포함) |
| 피코칭자 | role `COACHEE`이고 status `ACTIVE` |
| 코치 | role `COACH` |
| 본인 또는 코치 | 그 계획을 쓴 피코칭자이거나 코치 |

- 가입 승인 전 사용자(실명 입력 전, 가입 승인 대기)는 내 정보 조회, 실명 입력, 알림 기기 등록, 토큰 갱신만 할 수 있다
- 가입 승인 전 사용자가 그 밖의 API를 부르면 403 `SIGNUP_NOT_APPROVED`
- 다른 피코칭자의 계획에 접근하면 403이 아니라 404 `NOT_FOUND`. 그 계획이 있다는 사실도 알리지 않기 위해서다

### 에러 응답

| 필드 | 타입 | 설명 |
| --- | --- | --- |
| `code` | `string` | 에러 코드. 앱이 분기할 때 쓴다 (12장) |
| `message` | `string` | 화면에 그대로 보여줄 수 있는 한국어 문장 |
| `fieldErrors` | `FieldError[]` | 어느 칸이 문제인지. 응답 모양을 늘 같게 하려고 모든 에러에 보내고, 칸 오류가 없으면 빈 목록 `[]` (2026.12.3) |
| `fieldErrors[].field` | `string` | 문제가 된 요청 필드 이름 |
| `fieldErrors[].reason` | `string` | 이유 |

```json
{
  "code": "VALIDATION_ERROR",
  "message": "입력한 내용을 확인해 주세요",
  "fieldErrors": [
    { "field": "goal", "reason": "목표는 100자까지 쓸 수 있어요" }
  ]
}
```

- 예외: Spring에 닿기 전에 웹 서버(Tomcat)가 거절한 요청은 이 형식이 아니라 HTML 400으로 나간다. 앱의 정상 요청에서는 거의 생기지 않아 그대로 둔다 (2026.12.3)

### 계획 단계 (phase)

응답의 `phase`는 DB의 status와 날짜로 서버가 계산한다 (`docs/db-design.md` "계획 단계는 어떻게 아나").

| phase | PRD 단계 | 계산 |
| --- | --- | --- |
| `PENDING` | 승인 대기 | status PENDING |
| `REJECTED` | 반려됨 | status REJECTED |
| `APPROVED` | 승인됨 (내일 시작) | status APPROVED, 오늘 < 시작일 |
| `IN_PROGRESS` | 진행 중 | status APPROVED, 시작일 ≤ 오늘 ≤ 종료일 |
| `REVIEW_PENDING` | 복기 대기 | status APPROVED, 오늘 > 종료일 |
| `CHEER_PENDING` | 응원 대기 | status REVIEWED |
| `COMPLETED` | 완료 | status COMPLETED |
| `STOPPED` | 중단됨 | status STOPPED |

### 공통 응답 모양

아래 이름(User, Plan 등)은 엔드포인트의 응답에서 그대로 쓴다.

**User (사용자)**

| 필드 | 타입 | 설명 |
| --- | --- | --- |
| `id` | `number` | 사용자 ID |
| `role` | `string` | `COACH`, `COACHEE` |
| `status` | `string` | `NAME_REQUIRED`(실명 입력 전), `PENDING`(가입 승인 대기), `ACTIVE` |
| `realName` | `string 또는 null` | 실명. 실명 입력 전에는 null |
| `provider` | `string` | `KAKAO`, `GOOGLE`, `APPLE` |

**Plan (계획 상세)**

| 필드 | 타입 | 설명 |
| --- | --- | --- |
| `id` | `number` | 계획 ID |
| `goal` | `string` | 목표 한 문장 |
| `durationWeeks` | `number` | 4, 12, 20 |
| `totalDays` | `number` | 주 × 7 (28, 84, 140) |
| `phase` | `string` | 계획 단계 (위 표) |
| `startDate` | `date 또는 null` | 시작일. 승인 전에는 null |
| `endDate` | `date 또는 null` | 종료일. 승인 전에는 null |
| `dayNumber` | `number 또는 null` | 진행 중일 때 오늘이 몇째 날인지. 다른 단계에서는 null |
| `recordedDays` | `number` | 기록이 있는 날 수 (화면의 "기록한 날 26일") |
| `tasks` | `Task[]` | 매일 할 일 1\~3개, position 순 |
| `rejections` | `Rejection[]` | 반려 이력, 최근 것이 먼저 (F10). 없으면 빈 배열 |
| `review` | `Content 또는 null` | 복기 |
| `cheer` | `Content 또는 null` | 응원글 |
| `approvedAt` | `datetime 또는 null` | 계획 승인 시각 |
| `stoppedAt` | `datetime 또는 null` | 중단 시각 |
| `createdAt` | `datetime` | 처음 제출한 시각 |

**Task, Rejection, Content**

| 모양 | 필드 | 타입 | 설명 |
| --- | --- | --- | --- |
| Task (할 일) | `id` | `number` | 할 일 ID. 점수를 보낼 때 `taskId`로 쓴다 |
| Task | `position` | `number` | 1\~3 |
| Task | `title` | `string` | 할 일 이름 |
| Rejection (반려) | `reason` | `string` | 반려 사유 |
| Rejection | `createdAt` | `datetime` | 반려한 시각 |
| Content (복기, 응원글) | `content` | `string` | 본문 |
| Content | `createdAt` | `datetime` | 쓴 시각 |

**PlanSummary (지난 계획 요약)**

| 필드 | 타입 | 설명 |
| --- | --- | --- |
| `id` | `number` | 계획 ID |
| `goal` | `string` | 목표 |
| `durationWeeks` | `number` | 4, 12, 20 |
| `phase` | `string` | `COMPLETED`, `STOPPED` |
| `startDate` | `date` | 시작일 |
| `endDate` | `date` | 종료일 |
| `recordedDays` | `number` | 기록한 날 수 |

**Record (하루 기록)**

| 필드 | 타입 | 설명 |
| --- | --- | --- |
| `date` | `date` | 기록한 날 |
| `scores` | `Score[]` | 할 일마다 점수 하나 |
| `scores[].taskId` | `number` | 할 일 ID |
| `scores[].score` | `number` | 0\~10 정수 |
| `comment` | `string` | 하루 한마디. 1\~300자 |
| `updatedAt` | `datetime` | 마지막으로 저장한 시각 |

**Plan 예시**

```json
{
  "id": 31,
  "goal": "매일 30분 걸어서 체력을 기른다",
  "durationWeeks": 4,
  "totalDays": 28,
  "phase": "IN_PROGRESS",
  "startDate": "2026-11-26",
  "endDate": "2026-12-23",
  "dayNumber": 12,
  "recordedDays": 11,
  "tasks": [
    { "id": 101, "position": 1, "title": "30분 걷기" },
    { "id": 102, "position": 2, "title": "물 2L 마시기" }
  ],
  "rejections": [
    { "reason": "할 일을 조금 더 구체적으로 적어 볼까요", "createdAt": "2026-11-24T20:10:00+09:00" }
  ],
  "review": null,
  "cheer": null,
  "approvedAt": "2026-11-25T19:00:00+09:00",
  "stoppedAt": null,
  "createdAt": "2026-11-24T09:30:00+09:00"
}
```

- 예시의 날짜: 11월 25일 승인, 4주 → 시작일 11월 26일, 종료일 12월 23일

## 1. 전체 목록

| 묶음 | 메서드와 주소 | 권한 | 하는 일 | PRD |
| --- | --- | --- | --- | --- |
| 1 로그인 | `POST /api/auth/{provider}` | 공개 | 소셜 로그인. 처음이면 가입 | F1 |
| 1 로그인 | `POST /api/auth/refresh` | 공개 | 토큰 갱신 | F1 |
| 1 로그인 | `POST /api/auth/logout` | 피코칭자, 코치 | 로그아웃 | F6 |
| 1 로그인 | `DELETE /api/users/me` | 피코칭자 | 탈퇴 | F5 |
| 2 가입 | `GET /api/users/me` | 로그인 | 내 정보와 가입 상태 | F3 |
| 2 가입 | `PUT /api/users/me/name` | 로그인 | 실명 입력 | F2 |
| 3 가입 승인 | `GET /api/coach/signups` | 코치 | 가입 대기 목록 | F4 |
| 3 가입 승인 | `POST /api/coach/signups/{userId}/approve` | 코치 | 가입 승인 | F4 |
| 3 가입 승인 | `POST /api/coach/signups/{userId}/reject` | 코치 | 가입 거절 (계정 삭제) | F4 |
| 4 계획 | `POST /api/plans` | 피코칭자 | 계획 작성 | F7 |
| 4 계획 | `GET /api/plans/current` | 피코칭자 | 지금 계획 (홈) | F14 |
| 4 계획 | `GET /api/plans` | 피코칭자 | 지난 계획 목록 | F16 |
| 4 계획 | `GET /api/plans/{planId}` | 본인 또는 코치 | 계획 상세 (복기, 응원글 포함) | F16, F19, F21 |
| 4 계획 | `PUT /api/plans/{planId}` | 피코칭자 | 반려 뒤 재제출 | F10 |
| 4 계획 | `POST /api/plans/{planId}/stop` | 피코칭자 | 계획 중단 | F12 |
| 5 계획 승인 | `GET /api/coach/plans/pending` | 코치 | 승인 대기 계획 목록 | F8 |
| 5 계획 승인 | `POST /api/coach/plans/{planId}/approve` | 코치 | 계획 승인 | F8 |
| 5 계획 승인 | `POST /api/coach/plans/{planId}/reject` | 코치 | 계획 반려 (사유 필수) | F9 |
| 6 하루 기록 | `PUT /api/plans/{planId}/records/{date}` | 피코칭자 | 오늘, 어제 기록 쓰기와 고치기 | F13, F15 |
| 6 하루 기록 | `GET /api/plans/{planId}/records` | 본인 또는 코치 | 날짜별 기록 | F16, F21 |
| 7 복기와 응원 | `POST /api/plans/{planId}/review` | 피코칭자 | 복기 쓰기 | F17 |
| 7 복기와 응원 | `POST /api/coach/plans/{planId}/cheer` | 코치 | 응원글 쓰기 | F18 |
| 8 피코칭자 보기 | `GET /api/coach/coachees` | 코치 | 피코칭자 목록과 뱃지 | F20 |
| 8 피코칭자 보기 | `GET /api/coach/coachees/{userId}` | 코치 | 피코칭자 상세 | F21 |
| 9 알림 기기 | `PUT /api/devices` | 로그인 | 알림 받을 기기 등록 | N1\~N4 |
| 로컬 전용 | `POST /api/dev/login` | 공개 (local 프로필만) | 테스트 로그인 (14장) | 없음 |

## 2. 로그인 (묶음 1)

### `POST /api/auth/{provider}`

로그인 화면에서 카카오, 구글, Apple 버튼을 누르면 부른다. 앱이 소셜 로그인으로 받은 토큰을 서버에 넘기면, 서버가 그 사람이 누구인지 확인하고 kompass의 토큰을 돌려준다. 처음 로그인한 사람은 이때 계정이 만들어진다.

- 권한: 공개
- 개발 순서: kakao, google은 7단계, apple은 8단계(배포 준비)에서 만든다

**요청**

경로 변수

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `provider` | `string` | 필수 | `kakao`, `google`, `apple` |

본문

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `accessToken` | `string` | kakao일 때 필수 | 앱이 카카오 로그인으로 받은 액세스 토큰 |
| `idToken` | `string` | google일 때 필수 | 앱이 구글 로그인으로 받은 ID 토큰 |
| `identityToken` | `string` | apple일 때 필수 | 앱이 Apple 로그인으로 받은 ID 토큰 |
| `authorizationCode` | `string` | apple일 때 필수 | 처음 가입할 때 Apple 리프레시 토큰을 받는 데 쓴다 |

**응답 200**

| 필드 | 타입 | 설명 |
| --- | --- | --- |
| `accessToken` | `string` | 우리 액세스 토큰 (30분) |
| `refreshToken` | `string` | 우리 리프레시 토큰 (30일) |
| `user` | `User` | 로그인한 사용자 |

**서버가 하는 일**

1. 사용자 확인
   - kakao: 받은 액세스 토큰으로 카카오의 사용자 정보 API를 불러 회원번호를 받는다
   - google, apple: ID 토큰의 서명을 그 서비스의 공개키로 검증하고, 발급자(iss), 대상(aud, 우리 앱의 클라이언트 ID), 만료를 확인한다
2. 사용자 식별값(카카오 회원번호, 구글과 Apple의 sub)으로 사용자를 찾고, 없으면 새로 만든다 (role COACHEE, status NAME_REQUIRED)
3. apple은 처음 가입할 때 authorizationCode를 Apple의 /auth/token에서 리프레시 토큰으로 바꿔 암호화해 저장한다
4. 우리 액세스 토큰과 리프레시 토큰을 발급한다. 이 단계(사용자 찾기 또는 만들기, 토큰 발급)는 테스트 로그인과 같은 코드를 쓴다

- 앱은 user.status로 다음 화면을 정한다: NAME_REQUIRED → 실명 입력, PENDING → 가입 승인 대기, ACTIVE → 홈 (코치는 피코칭자 목록)
- 에러: 400 `UNSUPPORTED_PROVIDER`, 401 `INVALID_SOCIAL_TOKEN`

### `POST /api/auth/refresh`

액세스 토큰(30분)이 만료되면 앱이 알아서 부른다. 리프레시 토큰을 내고 새 액세스 토큰과 새 리프레시 토큰을 받는다. 사용자는 이 과정을 모른다. 덕분에 한 번 로그인하면 30일 동안 다시 로그인하지 않아도 된다 (F1).

- 권한: 공개

**요청**

본문

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `refreshToken` | `string` | 필수 | 가지고 있는 리프레시 토큰 |

**응답 200**

| 필드 | 타입 | 설명 |
| --- | --- | --- |
| `accessToken` | `string` | 새 액세스 토큰 |
| `refreshToken` | `string` | 새 리프레시 토큰. 이전 것은 지워진다 |

- 에러: 401 `INVALID_REFRESH_TOKEN` (없음, 만료, 이미 쓴 토큰). 앱은 로그인 화면으로 보낸다

### `POST /api/auth/logout`

설정 화면의 로그아웃 버튼. 이 기기의 리프레시 토큰과 알림 토큰을 서버에서 지워, 이 기기로는 더 이상 로그인이 유지되지 않고 알림도 오지 않게 한다. 응답을 받으면 앱은 저장해 둔 토큰을 지우고 로그인 화면으로 간다. JWT 방식이라 서버에 지울 세션이 없어서, 스프링 시큐리티 기본 로그아웃만으로는 이 두 행이 지워지지 않는다. 직접 만든 LogoutHandler를 붙이거나 일반 컨트롤러로 만든다.

- 권한: 피코칭자, 코치 (가입 승인 전에는 불가)

**요청**

본문

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `refreshToken` | `string` | 필수 | 지울 리프레시 토큰 |
| `expoPushToken` | `string` | 선택 | 이 기기의 알림 토큰. 있으면 함께 지운다 |

**응답 204**: 본문 없음

### `DELETE /api/users/me`

설정 화면의 탈퇴 버튼. 내 계정과 계획, 기록, 복기, 응원글을 모두 지운다. 되돌릴 수 없다.

- 권한: 피코칭자 (가입 승인 전에는 불가). 코치가 부르면 403 `COACH_CANNOT_WITHDRAW`
- 앱에서 한 번 더 확인한 뒤 부른다 (F5)

**요청**: 없음

**응답 204**: 본문 없음

- 서버가 하는 일: Apple 사용자면 Apple 토큰을 먼저 철회하고, 사용자 행을 실제로 지운다. CASCADE로 계획, 기록, 복기, 응원글, 토큰이 모두 지워진다. 철회가 실패해도 삭제는 진행한다

## 3. 가입 (묶음 2)

### `GET /api/users/me`

내 계정 정보와 가입 상태를 가져온다. 앱을 열 때 어느 화면(실명 입력, 가입 승인 대기, 홈)을 보여줄지 정하는 데 쓴다.

- 권한: 로그인

**요청**: 없음

**응답 200**: User

- 가입 승인 대기 화면은 앱을 열 때와 가입 승인 알림(N3)을 받을 때 이걸 불러 상태를 확인한다 (F3)

### `PUT /api/users/me/name`

첫 로그인 직후 실명 입력 화면의 확인 버튼. 실명을 저장하면 가입 승인 대기로 넘어가고, 코치에게 새 가입 요청 알림이 간다.

- 권한: 로그인, status NAME_REQUIRED일 때만

**요청**

본문

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `realName` | `string` | 필수 | 실명, 1\~20자 |

**응답 200**: User (status가 PENDING으로 바뀐 상태)

- 서버가 하는 일: 실명 저장, status를 PENDING으로. 코치에게 N4(새 가입 요청)
- 에러: 400 `VALIDATION_ERROR`, 409 `NAME_ALREADY_SET`

## 4. 코치: 가입 승인 (묶음 3)

### `GET /api/coach/signups`

코치의 가입 승인과 거절 화면. 가입 승인을 기다리는 사람 목록을 가져온다.

- 권한: 코치

**요청**: 없음

**응답 200**: 아래 항목의 배열. status PENDING인 사용자, 오래 기다린 순

| 필드 | 타입 | 설명 |
| --- | --- | --- |
| `userId` | `number` | 사용자 ID |
| `realName` | `string` | 실명 |
| `provider` | `string` | `KAKAO`, `GOOGLE`, `APPLE` |
| `requestedAt` | `datetime` | 실명을 제출한 시각. 목록은 이 시각이 이른 순서 |

### `POST /api/coach/signups/{userId}/approve`

가입 승인 화면의 승인 버튼. 그 사람이 앱을 쓸 수 있게 되고, 가입 승인 알림을 받는다.

- 권한: 코치

**요청**

경로 변수

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `userId` | `number` | 필수 | 승인할 사용자 ID |

**응답 200**: User (status가 ACTIVE로 바뀐 상태)

- 서버가 하는 일: status PENDING → ACTIVE, approved_at 기록. 피코칭자에게 N3(가입 승인)
- 에러: 404 `NOT_FOUND`, 409 `NOT_PENDING_SIGNUP`

### `POST /api/coach/signups/{userId}/reject`

가입 승인 화면의 거절 버튼. 그 사람의 계정을 지운다.

- 권한: 코치

**요청**

경로 변수

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `userId` | `number` | 필수 | 거절할 사용자 ID |

**응답 204**: 본문 없음

- 서버가 하는 일: PENDING 사용자를 실제로 지운다. Apple 사용자면 토큰을 먼저 철회한다. 기기 토큰도 함께 지워지므로 거절 알림은 보내지 않는다
- 에러: 404 `NOT_FOUND`, 409 `NOT_PENDING_SIGNUP`

## 5. 피코칭자: 계획 (묶음 4)

### `POST /api/plans`

계획 작성 화면의 제출 버튼. 목표, 매일 할 일, 기간을 내면 코치의 승인을 기다리는 새 계획이 된다.

- 권한: 피코칭자

**요청**

본문

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `goal` | `string` | 필수 | 목표 한 문장, 1\~100자 |
| `durationWeeks` | `number` | 필수 | 4, 12, 20 중 하나 |
| `tasks` | `string[]` | 필수 | 매일 할 일 1\~3개, 각 1\~30자. 적은 순서가 position |

**응답 201**: Plan (phase PENDING)

- 계획은 한 번에 하나: 가장 최근 계획의 phase가 COMPLETED나 STOPPED가 아니면 409 `PLAN_ALREADY_EXISTS`
- 서버가 하는 일: status PENDING으로 저장. 코치에게 N4(계획 제출)
- 에러: 400 `VALIDATION_ERROR`, 409 `PLAN_ALREADY_EXISTS`

### `GET /api/plans/current`

피코칭자 홈 화면. 지금 계획 하나와 오늘, 어제 기록을 했는지를 가져와 홈에 어떤 카드를 보여줄지 정한다. 오늘 기록 화면 맨 위의 목표 문장과 할 일도 이것으로 보여준다 (F14).

- 권한: 피코칭자

**요청**: 없음

**응답 200**

| 필드 | 타입 | 설명 |
| --- | --- | --- |
| `plan` | `Plan 또는 null` | 가장 최근 계획 하나. 계획을 한 번도 안 썼으면 null |
| `todayRecorded` | `boolean` | 진행 중일 때 오늘 기록을 했는지. 다른 단계에서는 false |
| `yesterdayRecorded` | `boolean` | 어제 날짜의 기록이 있는지. 계획이 없거나 어제 기록이 없으면 false (2026.12.16) |

홈 화면은 phase로 카드를 고른다.

| phase | 홈 카드 |
| --- | --- |
| plan이 null, `STOPPED` | 계획 작성 전 |
| `PENDING` | 승인 대기 |
| `REJECTED` | 반려됨 (rejections의 첫 번째 사유를 보여줌) |
| `APPROVED` | 내일 시작 |
| `IN_PROGRESS` | 오늘 기록 |
| `REVIEW_PENDING` | 복기 쓰기 |
| `CHEER_PENDING` | 응원 대기 |
| `COMPLETED` | 응원글 도착, 새 계획 쓰기 |

- 오늘 버튼: `IN_PROGRESS`이면 늘 보인다. `todayRecorded`가 false면 "오늘 기록하기", true면 "오늘 기록 수정하기" (F15, 2026.12.16)
- 어제 버튼: `IN_PROGRESS`이고 `dayNumber` > 1일 때, 또는 `REVIEW_PENDING`이고 어제가 종료일일 때만 보인다. 어제 기록이 없으면 "어제 기록하기", 있으면 "어제 기록 수정하기". 어제 기록이 있는지는 `yesterdayRecorded`로 본다 (F15, 2026.12.16)

### `GET /api/plans`

지난 계획 화면의 목록. 끝났거나 중단한 내 계획들을 가져온다.

- 권한: 피코칭자

**요청**: 없음

**응답 200**: PlanSummary 배열. 내 지난 계획(COMPLETED, STOPPED), 최근 순

### `GET /api/plans/{planId}`

계획 하나의 모든 내용(목표, 할 일, 반려 이력, 복기, 응원글)을 가져온다. 지난 계획을 눌렀을 때, 코치가 복기를 볼 때 쓴다.

- 권한: 본인 또는 코치

**요청**

경로 변수

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `planId` | `number` | 필수 | 계획 ID |

**응답 200**: Plan

- 복기와 응원글은 Plan의 review, cheer로 본다 (F19)
- 에러: 404 `NOT_FOUND`

### `PUT /api/plans/{planId}`

반려된 계획을 고쳐서 다시 제출한다. 계획 작성 화면을 고치기 상태로 열어 반려 사유를 보며 고친 뒤 제출 버튼을 누르면 부른다.

- 권한: 피코칭자, 본인 계획, phase REJECTED일 때만

**요청**

경로 변수

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `planId` | `number` | 필수 | 계획 ID |

본문

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `goal` | `string` | 필수 | 목표 한 문장, 1\~100자 |
| `durationWeeks` | `number` | 필수 | 4, 12, 20 중 하나 |
| `tasks` | `string[]` | 필수 | 매일 할 일 1\~3개, 각 1\~30자 |

**응답 200**: Plan (phase PENDING)

- 서버가 하는 일: goal과 기간을 고치고, 기존 할 일은 소프트 삭제한 뒤 새로 저장한다. 반려 이력은 그대로 남긴다. status를 PENDING으로. 코치에게 N4(재제출)
- 에러: 400 `VALIDATION_ERROR`, 404 `NOT_FOUND`, 409 `PLAN_NOT_REJECTED`

### `POST /api/plans/{planId}/stop`

진행 중인 계획을 그만둔다. 그때까지의 기록은 남고, 복기 없이 끝난다. 그 뒤 새 계획을 쓸 수 있다.

- 권한: 피코칭자, 본인 계획, phase IN_PROGRESS일 때만. 승인됨(내일 시작)에서는 중단할 수 없다
- 앱에서 한 번 더 확인한 뒤 부른다 (F12)

**요청**

경로 변수

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `planId` | `number` | 필수 | 계획 ID |

**응답 200**: Plan (phase STOPPED)

- 서버가 하는 일: status STOPPED, stopped_at 기록. 기록은 남는다
- 에러: 404 `NOT_FOUND`, 409 `PLAN_NOT_STOPPABLE`

## 6. 코치: 계획 승인 (묶음 5)

### `GET /api/coach/plans/pending`

코치의 계획 승인과 반려 화면. 승인을 기다리는 계획 목록을 피코칭자 이름, 목표, 할 일과 함께 가져온다.

- 권한: 코치

**요청**: 없음

**응답 200**: 아래 항목의 배열. phase PENDING인 계획, 오래 기다린 순

| 필드 | 타입 | 설명 |
| --- | --- | --- |
| `planId` | `number` | 계획 ID |
| `userId` | `number` | 피코칭자 ID |
| `realName` | `string` | 피코칭자 실명 |
| `goal` | `string` | 목표 |
| `durationWeeks` | `number` | 4, 12, 20 |
| `tasks` | `Task[]` | 매일 할 일 |
| `submittedAt` | `datetime` | 마지막으로 제출한 시각 |
| `resubmitted` | `boolean` | 반려된 적이 있으면 true |

### `POST /api/coach/plans/{planId}/approve`

계획 승인 화면의 승인 버튼. 다음 날부터 기간이 시작되고, 피코칭자에게 계획 승인 알림이 간다.

- 권한: 코치, phase PENDING일 때만

**요청**

경로 변수

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `planId` | `number` | 필수 | 계획 ID |

**응답 200**: Plan (phase APPROVED)

- 서버가 하는 일: 시작일 = 승인한 날(한국) + 1일, 종료일 = 시작일 + (7 × 주 수) − 1일, approved_at 기록, status APPROVED. 피코칭자에게 N3(계획 승인)
- 에러: 404 `NOT_FOUND`, 409 `PLAN_NOT_PENDING`

### `POST /api/coach/plans/{planId}/reject`

계획 승인 화면의 반려 버튼. 반려 사유를 적어 돌려보내고, 피코칭자에게 계획 반려 알림이 간다.

- 권한: 코치, phase PENDING일 때만

**요청**

경로 변수

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `planId` | `number` | 필수 | 계획 ID |

본문

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `reason` | `string` | 필수 | 반려 사유, 1\~300자 (F9) |

**응답 200**: Plan (phase REJECTED)

- 서버가 하는 일: 반려 이력 추가, status REJECTED. 피코칭자에게 N3(계획 반려)
- 에러: 400 `VALIDATION_ERROR`, 404 `NOT_FOUND`, 409 `PLAN_NOT_PENDING`

## 7. 하루 기록 (묶음 6)

### `PUT /api/plans/{planId}/records/{date}`

오늘 기록 화면의 저장 버튼. 할 일마다 점수와 하루 한마디를 저장한다. 어제 기록을 쓰거나 고칠 때도 같은 API를 쓴다. 같은 날짜로 다시 보내면 덮어쓴다.

- 권한: 피코칭자, 본인 계획

**요청**

경로 변수

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `planId` | `number` | 필수 | 계획 ID |
| `date` | `date` | 필수 | 기록할 날. 오늘이나 어제 |

본문

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `scores` | `Score[]` | 필수 | 그 계획의 할 일 전부에 하나씩 |
| `scores[].taskId` | `number` | 필수 | 할 일 ID (Task의 id) |
| `scores[].score` | `number` | 필수 | 0\~10 정수 |
| `comment` | `string` | 필수 | 하루 한마디, 1\~300자. 앞뒤 공백을 지운 뒤 세고, 비었거나 공백뿐이면 400 `VALIDATION_ERROR` (2026.12.15 민수 결정) |

**응답 200**: Record

- 검증
  - date는 오늘이나 어제이고, 시작일부터 종료일 사이여야 한다. 아니면 400 `RECORD_DATE_NOT_ALLOWED` (F15)
  - 계획 status가 APPROVED여야 한다. 승인 대기, 반려, 중단, 복기를 낸 계획은 409 `PLAN_NOT_RECORDABLE`. status를 날짜보다 먼저 본다
  - 할 일 점수가 빠지면 400 `SCORES_INCOMPLETE` (F13). 다른 계획의 taskId나 같은 taskId를 두 번 보내면 400 `VALIDATION_ERROR` (fieldErrors는 빈 배열)
- 종료일 다음날에도 어제(종료일) 기록은 쓸 수 있다. F15 규칙을 그대로 따른 것이다
- daily_records와 task_scores를 한 트랜잭션으로 저장한다

### `GET /api/plans/{planId}/records`

계획 하나의 날짜별 기록을 가져온다. 피코칭자의 내 기록 화면과 코치의 피코칭자 상세 화면에서 쓴다.

- 권한: 본인 또는 코치

**요청**

경로 변수

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `planId` | `number` | 필수 | 계획 ID |

**응답 200**: Record 배열. 기록이 있는 날만 날짜순

- 기록이 없는 날은 앱이 "기록 없음"으로 보여준다 (PRD 4장 빈 날)
- 오늘 기록 화면은 이 목록에서 오늘 기록을 찾아 미리 채운다
- 에러: 404 `NOT_FOUND`

## 8. 복기와 응원글 (묶음 7)

### `POST /api/plans/{planId}/review`

복기 쓰기 화면의 제출 버튼. 기간이 끝난 다음 날부터 한 번 쓸 수 있고, 코치에게 복기 제출 알림이 간다.

- 권한: 피코칭자, 본인 계획, phase REVIEW_PENDING일 때만

**요청**

경로 변수

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `planId` | `number` | 필수 | 계획 ID |

본문

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `content` | `string` | 필수 | 복기, 1\~2000자 (F17) |

**응답 201**: Plan (phase CHEER_PENDING)

- 서버가 하는 일: 복기 저장, status REVIEWED. 코치에게 N4(복기 제출)
- 에러: 400 `VALIDATION_ERROR`, 404 `NOT_FOUND`, 409 `REVIEW_NOT_AVAILABLE` (아직 종료 전, 이미 냄, 중단됨)

### `POST /api/coach/plans/{planId}/cheer`

코치의 복기 보기와 응원글 쓰기 화면의 제출 버튼. 복기마다 한 번 쓸 수 있고, 쓰면 그 계획이 완료된다. 피코칭자에게 응원글 도착 알림이 간다.

- 권한: 코치, phase CHEER_PENDING일 때만

**요청**

경로 변수

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `planId` | `number` | 필수 | 계획 ID |

본문

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `content` | `string` | 필수 | 응원글, 1\~2000자 (F18) |

**응답 201**: Plan (phase COMPLETED)

- 서버가 하는 일: 응원글 저장, status COMPLETED. 피코칭자에게 N3(응원글 도착)
- 에러: 400 `VALIDATION_ERROR`, 404 `NOT_FOUND`, 409 `CHEER_NOT_AVAILABLE`

## 9. 코치: 피코칭자 보기 (묶음 8)

### `GET /api/coach/coachees`

코치의 첫 화면인 피코칭자 목록. 피코칭자마다 이름, 상태 뱃지, 지금 계획 요약을 가져오고, 코치가 할 일이 있는 사람이 위에 온다.

- 권한: 코치

**요청**: 없음

**응답 200**: 아래 항목의 배열. 실명을 입력한 피코칭자 전부 (NAME_REQUIRED는 빼고)

| 필드 | 타입 | 설명 |
| --- | --- | --- |
| `userId` | `number` | 피코칭자 ID |
| `realName` | `string` | 실명 |
| `badge` | `string` | 뱃지 (아래 표) |
| `currentPlan` | `object 또는 null` | 가장 최근 계획의 요약. 계획이 없으면 null |
| `currentPlan.id` | `number` | 계획 ID |
| `currentPlan.goal` | `string` | 목표 |
| `currentPlan.phase` | `string` | 계획 단계 |
| `currentPlan.durationWeeks` | `number` | 4, 12, 20 |
| `currentPlan.dayNumber` | `number 또는 null` | 진행 중일 때 몇째 날 |
| `currentPlan.totalDays` | `number` | 전체 일 수 |

뱃지 정하는 법. PRD F20의 뱃지 5개에 없는 단계는 아래처럼 묶는다.

| badge | 화면 뱃지 | 조건 |
| --- | --- | --- |
| `SIGNUP_PENDING` | 가입 대기 | 사용자 status PENDING |
| `PLAN_PENDING` | 계획 승인 대기 | 최근 계획 phase PENDING |
| `CHEER_PENDING` | 응원 대기 | 최근 계획 phase CHEER_PENDING |
| `IN_PROGRESS` | 진행 중 | 최근 계획 phase APPROVED, IN_PROGRESS, REVIEW_PENDING |
| `NO_PLAN` | 계획 작성 전 | 계획 없음, 최근 계획 phase REJECTED, COMPLETED, STOPPED |

- 순서: 코치가 할 일이 있는 사람이 먼저다 (F20). SIGNUP_PENDING, PLAN_PENDING, CHEER_PENDING을 오래 기다린 순으로, 그다음 IN_PROGRESS, NO_PLAN을 이름순으로
  - 기다리기 시작한 시각: SIGNUP_PENDING은 실명을 제출한 시각, PLAN_PENDING은 계획을 제출한 시각, CHEER_PENDING은 복기를 쓴 시각이다. 시각이 없으면 기다리는 묶음의 맨 뒤에 둔다 (2026.12.16)
  - 이름순: 글자 하나씩 비교한다. 한글, 영문 대문자, 영문 소문자, 그 밖의 글자(숫자, 띄어쓰기, 기호) 순이고, 같은 묶음 안은 유니코드 순(한글은 가나다순)이다. 앞 글자가 모두 같으면 짧은 이름이 앞이다 (2026.12.16)
  - 시각이나 이름이 같으면 사용자 id 순이다 (2026.12.16)

### `GET /api/coach/coachees/{userId}`

코치의 피코칭자 상세 화면. 그 사람의 지금 계획과 지난 계획 목록을 가져온다.

- 권한: 코치

**요청**

경로 변수

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `userId` | `number` | 필수 | 피코칭자 ID |

**응답 200**

| 필드 | 타입 | 설명 |
| --- | --- | --- |
| `user` | `User` | 피코칭자 |
| `currentPlan` | `Plan 또는 null` | 가장 최근 계획 (COMPLETED, STOPPED가 아닌 것). 없으면 null |
| `pastPlans` | `PlanSummary[]` | 지난 계획, 최근 순 |

- 날짜별 기록은 `GET /api/plans/{planId}/records`로 본다
- 코치는 보기만 한다. 기간 중 기록에 반응하는 API는 없다 (F21)
- 에러: 404 `NOT_FOUND`

## 10. 알림 기기 (묶음 9)

### `PUT /api/devices`

알림을 받을 휴대폰을 서버에 알린다. 사용자가 누르는 버튼은 없고, 앱을 열 때마다 앱이 알아서 부른다.

- 권한: 로그인. 가입 승인 대기도 부를 수 있다. 가입 승인 알림(N3)을 받아야 하기 때문이다

**요청**

본문

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `expoPushToken` | `string` | 필수 | Expo 푸시 토큰 (`ExponentPushToken[...]`) |
| `platform` | `string` | 필수 | `IOS`, `ANDROID` |

**응답 204**: 본문 없음

- 같은 토큰이 이미 있으면 그 행의 사용자를 지금 사용자로 바꾼다 (한 기기에서 다른 계정으로 로그인한 경우)
- 기기 토큰 삭제는 로그아웃(`POST /api/auth/logout`)과 탈퇴(`DELETE /api/users/me`)에서 함께 처리한다. 따로 API를 두지 않는다

## 11. API가 아닌 서버 작업

| 작업 | 언제 | 하는 일 |
| --- | --- | --- |
| N1 매일 체크 알림 | 매일 21:00 **(임시)** | 진행 중인 계획이 있고 오늘 기록이 없는 피코칭자에게 |
| N2 복기 알림 | 매일 09:00 | 종료일이 어제인 계획의 피코칭자에게 |
| N3, N4 | 해당 API가 성공한 직후 | 위 API마다 적은 대로 |
| 만료 토큰 정리 | 매일 04:00 | 만료된 refresh_tokens 행 삭제 |
| 알림 기기 정리 | 푸시를 보낸 뒤 | Expo가 DeviceNotRegistered라고 답한 기기 토큰 행 삭제 |

- 알림은 트랜잭션이 커밋된 뒤에 보낸다
- 알림 보내기에 실패해도 원래 API는 성공으로 처리한다. 승인 같은 일 자체는 이미 끝났기 때문이다

## 12. 에러 코드 목록

| HTTP | code | 언제 |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | 글자 수, 값 범위, 필수 값이 맞지 않음. fieldErrors 포함. 본문이 JSON으로 읽히지 않을 때, 없는 메서드(405), 지원하지 않는 형식(415)에도 쓰고 이때 fieldErrors는 `[]` (2026.12.3) |
| 400 | `UNSUPPORTED_PROVIDER` | kakao, google, apple이 아닌 로그인 방식 |
| 400 | `RECORD_DATE_NOT_ALLOWED` | 오늘이나 어제가 아니거나 기간 밖인 날짜 |
| 400 | `SCORES_INCOMPLETE` | 할 일 점수가 빠짐 |
| 401 | `UNAUTHORIZED` | 토큰이 없거나 잘못됨 |
| 401 | `TOKEN_EXPIRED` | 액세스 토큰 만료. 앱이 리프레시한다 |
| 401 | `INVALID_SOCIAL_TOKEN` | 소셜 로그인 토큰 확인 실패 |
| 401 | `INVALID_REFRESH_TOKEN` | 리프레시 토큰이 없음, 만료, 이미 씀 |
| 403 | `FORBIDDEN` | 권한 없음 (피코칭자가 코치 API를 부르는 등) |
| 403 | `SIGNUP_NOT_APPROVED` | 가입 승인 전 사용자가 허용되지 않은 API를 부름 |
| 403 | `COACH_CANNOT_WITHDRAW` | 코치가 탈퇴를 부름 |
| 404 | `NOT_FOUND` | 없거나, 남의 계획 |
| 409 | `NAME_ALREADY_SET` | 실명을 이미 입력함 |
| 409 | `NOT_PENDING_SIGNUP` | 가입 대기 상태가 아닌 사용자를 승인, 거절 |
| 409 | `PLAN_ALREADY_EXISTS` | 지금 계획이 끝나기 전에 새 계획을 씀 |
| 409 | `PLAN_NOT_REJECTED` | 반려되지 않은 계획을 재제출 |
| 409 | `PLAN_NOT_STOPPABLE` | 중단할 수 없는 단계 |
| 409 | `PLAN_NOT_PENDING` | 승인 대기가 아닌 계획을 승인, 반려 |
| 409 | `PLAN_NOT_RECORDABLE` | 승인된 계획이 아닌데 기록 (승인 대기, 반려, 중단, 복기를 냄) |
| 409 | `REVIEW_NOT_AVAILABLE` | 복기를 쓸 수 없는 단계 |
| 409 | `CHEER_NOT_AVAILABLE` | 응원글을 쓸 수 없는 단계 |
| 500 | `INTERNAL_ERROR` | 서버 오류 |

- 서버가 꺼져 있으면 응답 자체가 없다. 이때 앱은 "잠시 후 다시 시도해 주세요"를 보여준다

## 13. 확정한 것 (2026.11.25)

버전 1은 최대한 기본 기능으로만 구성한다는 원칙으로 정했다.

1. **승인 전 사용자:** 내 정보 조회, 실명 입력, 알림 기기 등록, 토큰 갱신만 허용한다. 로그아웃과 탈퇴는 승인 뒤에만 된다 (토큰 갱신은 0장에 맞춰 2026.12.3에 더함)
2. **카카오 로그인:** 액세스 토큰으로 카카오 사용자 정보 API를 부르는 방식. OpenID Connect는 쓰지 않는다
3. **계획 중단:** 진행 중일 때만
4. **코치 목록 뱃지:** 9장 표 그대로

## 14. 로컬 전용: 테스트 로그인 (2026.11.26 결정)

소셜 로그인(7단계) 전에 기능을 개발하고 테스트하기 위한 임시 입구다. **local 프로필에서만 만들어지고, prod에는 없다.**

### `POST /api/dev/login`

테스트 계정 하나를 골라 바로 로그인한다. 소셜 확인만 건너뛰고, 그 뒤(토큰 발급)는 진짜 로그인과 같은 코드를 쓴다. 앱은 개발 모드에서만 로그인 화면에 테스트 로그인 버튼을 보여준다.

- 권한: 공개 (local 프로필에서만 존재)

**요청**

본문

| 필드 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| `account` | `string` | 필수 | 테스트 계정 이름 (아래 표) |

**응답 200**: `POST /api/auth/{provider}`와 같다 (`accessToken`, `refreshToken`, `user`)

**테스트 계정** (local 프로필 전용 마이그레이션으로 넣는다)

| account | role | status | 쓰임 |
| --- | --- | --- | --- |
| `coach` | COACH | ACTIVE | 코치 화면 확인 |
| `coachee1` | COACHEE | ACTIVE | 피코칭자 기능 확인 |
| `coachee2` | COACHEE | ACTIVE | 피코칭자끼리 기록이 안 보이는지 확인 |
| `newbie` | COACHEE | NAME_REQUIRED | 실명 입력과 가입 승인 흐름 확인 |

- 테스트 계정의 provider는 `KAKAO`, provider_user_id는 `dev-{account}`로 넣는다
- 없는 account를 보내면 400 `VALIDATION_ERROR`
- 가입 승인 흐름을 다시 시험할 수 있도록, 세부(계정 초기화 방법 등)는 2단계 프롬프트에서 정한다
