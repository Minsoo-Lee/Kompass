# 2단계: 처음 계획과 달라진 것

정리한 날짜: 2026-12-12

비교한 커밋: `46b13c8`(2-1), `2179c10`(2-2), `995946d`(2-3), `ff43b51`(2-4), `f498cb1`(2-5), `3759d89`(2-6), `7d8e5bb`(2-7), `f4b0bd4`(2-8), 코드 리뷰 후속 `b721a25`, `f1222df`.
주소, 필드 이름, 에러 코드, 글자 수 제한은 문서와 같다. 기능마다 자세한 내용은 `changes/stage-2-notes.md`에 있다.

경로 앞부분 `backend/src/main/java/com/kompass/`는 `{main}`, `backend/src/test/java/com/kompass/`는 `{test}`로 줄인다.

## 1. 문서와 다르게 만든 것

없음.

이 단계에서 문서 자체를 고친 곳은 아래 두 가지다.

- **가입 요청 시각 (코드 리뷰 후속):** `users.name_created_at`(실명을 제출한 시각)을 더하고, 가입 승인 목록의 `requestedAt`과 정렬에 쓴다. 전에는 첫 로그인 시각(`created_at`)이라 실명을 늦게 낸 사람이 앞에 섰다. 민수가 정했고, 민수의 요청으로 Claude가 노션과 `docs/`를 함께 고쳤다. (`docs/db-design.md`, `docs/api-spec.md`, `backend/src/main/resources/db/migration/V2__users_name_created_at.sql`)
- **로컬 DB 초기화 명령:** 직접 확인 전에 남은 데이터를 지우는 명령을 CLAUDE.md 명령어 목록에 더했다(2-5, 민수 결정). (`CLAUDE.md`)

## 2. 문서에 없어서 새로 정한 것

### 토큰과 권한 (2-1, 2-3)

- **토큰 내용:** 액세스 토큰에는 사용자 ID만 담는다. 역할과 상태는 요청마다 DB에서 읽어, 승인과 탈퇴가 바로 반영된다. (`{main}/global/security/AccessTokenProvider.java`, `JwtAuthenticationFilter.java`)
- **`JWT_SECRET`:** 글자를 그대로 키로 쓴다. 없거나 32바이트보다 짧으면 모든 환경에서 서버가 켜지지 않는다. (`AccessTokenProvider.java`, `{main}/global/config/ProdEnvironmentCheck.java`, `.env.example`)
- **코치 주소:** `/api/coach` 아래는 메서드와 관계없이 모두 코치만 부른다(민수 결정). (`{main}/global/security/SecurityConfig.java`)
- **표에 없는 주소:** 승인된 사용자는 404, 승인 전 사용자는 403 `SIGNUP_NOT_APPROVED`다. HEAD는 GET과 같은 권한이다. (`SecurityConfig.java`)
- **빈 리프레시 토큰:** 칸이 없거나 공백뿐이면 400 `VALIDATION_ERROR`, 값은 있지만 쓸 수 없으면 401 `INVALID_REFRESH_TOKEN`이다(민수 결정). (`{main}/auth/dto/RefreshRequest.java`, `LogoutRequest.java`)
- **로그아웃:** 본인의 행만 지우고, 지울 행이 없어도 204다(민수 결정). (`{main}/auth/service/LogoutService.java`)
- **동시 요청과 잠금:** 갱신은 이전 행을 실제로 지운 요청 하나만 성공한다. 갱신, 로그아웃, 발급은 사용자 행을 먼저 잡아(`lockAgainstDelete`, `FOR KEY SHARE`) 탈퇴, 거절과 교착을 막는다. (`{main}/auth/service/TokenService.java`, `{main}/user/repository/UserRepository.java`)

### 테스트 로그인 (2-2)

- **테스트 계정:** `db/local/R__dev_accounts.sql` 반복 마이그레이션으로 넣는다. 실명과 승인 시각은 고정값이다. `local`과 `prod`를 함께 켜면 테스트 로그인도 계정 SQL도 쓰지 않는다. (`backend/src/main/resources/db/local/R__dev_accounts.sql`, `{main}/global/config/DevAccountMigrationConfig.java`)
- **로컬 DB:** 테스트 계정이 들어간 DB에는 `local`로만 서버를 켤 수 있다. (`R__dev_accounts.sql`)
- **리프레시 토큰 값:** 무작위 32바이트를 43자로 적은 값이다. (`TokenService.java`)

### 실명, 가입 승인, 탈퇴 (2-4 ~ 2-6)

- **실명 공백:** NBSP 같은 유니코드 공백도 앞뒤에서 지운다. 보이지 않는 글자는 400이다(민수 결정). (`{main}/user/dto/UpdateNameRequest.java`)
- **동시 처리:** 실명 입력, 승인, 거절, 탈퇴는 모두 조건부 UPDATE/DELETE 한 문장으로 처리한다. 한 요청만 성공하고 나머지는 문서의 에러 코드로 답한다. (`UserRepository.java`, `{main}/user/service/UserService.java`, `SignupService.java`)
- **404와 409:** 소프트 삭제된 사용자는 404, 코치 계정을 승인하거나 거절하면 409다. (`SignupService.java`)
- **로그:** 요청과 응답 객체를 글자로 바꿔도 토큰과 실명이 나오지 않는다. (`{main}/auth/dto/IssuedTokens.java`, `UpdateNameRequest.java`, `SignupResponse.java`)

### 앱 (2-7, 2-8, 코드 리뷰 후속)

- **승인 뒤 화면:** api-spec 2장을 따라 홈으로 보낸다(민수 결정). prd F3는 "계획 작성 화면"이다. 3단계에서 계획이 없으면 홈이 계획 작성으로 이어지게 한다. (`app/src/routes.ts`)
- **로그인 401 문구:** "잠시 후 다시 시도해 주세요"를 보여 준다(민수 결정). (`app/app/(auth)/login.tsx`, `app/src/api/client.ts`)
- **가입 거절 안내:** 만들지 않는다. 거절된 사람은 설명 없이 로그인 화면으로 간다(민수 결정).
- **토큰 갱신:** `TOKEN_EXPIRED`면 한 번만 갱신하고 다시 보낸다. 동시 만료에도 갱신은 하나만 돈다. 400/401이면 로그인 화면으로 가고, 연결 오류와 5xx는 토큰을 남긴다. (`app/src/api/client.ts`)
- **로그아웃 토큰:** 진행 중인 갱신을 기다린 뒤, 보낼 때마다 그 순간 저장된 리프레시 토큰을 보낸다. 서버 응답이 실패해도 휴대폰 토큰은 지운다. (`app/src/api/client.ts`, `app/src/api/auth.ts`)
- **첫 화면:** 토큰이 없으면 로그인 화면으로 간다. 서버나 휴대폰 저장소에서 실패하면 "다시 시도" 버튼을 보여 준다(코드 리뷰 후속). (`app/app/index.tsx`)
- **확인 창:** 거절과 탈퇴에만 띄운다(민수 결정). (`app/app/(coach)/signup-approval.tsx`, `app/app/settings.tsx`)
- **탈퇴 버튼:** 피코칭자에게만 보인다. (`app/app/settings.tsx`)
- **새 라이브러리:** `expo-secure-store` ~58.0.4. 토큰을 안전한 저장소에만 둔다. (`app/package.json`)

### 1단계에서 미룬 것 중 끝낸 것

- `token_hash`의 CHAR(64)를 엔티티에서 맞췄다. `V1__init.sql`은 그대로다. (`{main}/auth/domain/RefreshToken.java`)
- 실제 토큰으로 401, 403을 확인하는 자동 테스트를 넣었다. (`{test}/global/security/AuthOverHttpTest.java`)
- 앱 세 가지를 끝냈다: 모르는 에러 코드도 서버 문구를 보여 준다, `10.0.2.2`는 개발 모드에서만 쓴다, 글자 굵기와 글꼴을 맞췄다. (`app/src/api/client.ts`, `app/src/components/AppText.tsx`)
- 승인 전에도 토큰 갱신을 허용했다(api-spec 0장).

## 3. 나중 단계로 미룬 것

### 3~5단계

- 홈에서 계획이 없으면 계획 작성으로 이어지게 한다. (`app/src/routes.ts`)
- 새 테이블의 FK에 `ON DELETE CASCADE`를 넣고 "탈퇴하면 함께 지워짐" 테스트를 더한다.
- 탭과 가입 대기 뱃지는 피코칭자 목록과 홈을 만들 때 정한다. (`app/app/(coach)/coachees.tsx`, `app/app/(coachee)/home.tsx`)
- "본인 또는 코치" 권한에서 본인의 계획인지는 서비스가 확인하고, 남의 계획이면 404다. (`SecurityConfig.java`)

### 6단계

- 알림 N3(가입 승인), N4(새 가입 요청). 자리에 TODO만 있다. (`SignupService.java`, `UserService.java`)
- 로그아웃 때 이 기기의 `expoPushToken`을 함께 보낸다. (`app/src/api/auth.ts`)
- `PUT /api/devices`는 기기 행보다 `lockAgainstDelete`를 먼저 부른다. `DeviceToken` 생성자도 이때 더한다. (`{main}/notification/domain/DeviceToken.java`)

### 7, 8단계

- 소셜 로그인은 provider와 식별값만 받는 `findOrCreate`를 쓴다. `INVALID_SOCIAL_TOKEN`도 이때 확인한다. (`{main}/user/service/UserRegistrationService.java`, `{test}/global/security/PermissionTest.java`)
- Apple: 처음 가입인지 알아내는 방법, 거절과 탈퇴 때 토큰 철회. 자리에 TODO만 있다. (`UserRegistrationService.java`, `SignupService.java`, `UserService.java`)

### 시기를 정하지 않음

- 실명 글자 수를 UTF-16 단위로 센다. 이모지나 드문 한자는 2자로 센다(코드 리뷰 후속에서 미룸). (`UpdateNameRequest.java`, `app/app/(auth)/real-name.tsx`)
- 만료된 refresh_tokens 행을 매일 04:00에 지우는 정리 작업(api-spec 11장)은 만들지 않았다. (`TokenService.java`)
- 서버 전체의 요청 본문 크기 제한. 출시 준비 때 정하는 것을 추천한다.
- 앱의 작은 문제들(모두 낮음):
  - 설정 화면에서 내 정보를 못 읽으면 탈퇴 버튼이 숨은 채 남는다.
  - 승인/거절 뒤 목록 다시 읽기가 실패하면 "다시 시도"가 없다.
  - 로그아웃과 토큰 갱신이 겹치면 다음 실행 때 자동 로그인될 수 있다.
  - `goToLogin`이 겹치면 개발 모드에서 경고가 뜬다.
  - (`app/app/settings.tsx`, `app/app/(coach)/signup-approval.tsx`, `app/src/api/client.ts`)
- "잠시 후 다시 시도해 주세요"가 직접 적힌 곳을 `RETRY_LATER_MESSAGE`로 바꾼다. (`app/app/(auth)/real-name.tsx`, `app/app/index.tsx`)
- `npx expo install --check`의 버전 차이 3개: expo-status-bar, react-native, react-native-screens.
- 제목 줄이 있는 화면에 입력 칸을 넣을 때 `keyboardVerticalOffset`을 더한다. (`app/src/components/Screen.tsx`)

## 민수가 정해야 할 것

1. `docs/architecture.md` 7장의 운영 환경 변수에 `JWT_SECRET`을 더할지(2-1).
2. 실명 글자 수를 세는 단위(UTF-16 또는 글자 단위)와 고칠 시기.
3. 요청 본문 크기 제한을 정할 시기.

4, 5번은 2026-12-13에 처리했다: `.claude/settings.json`과 `.gitignore`를 이 정리와 함께 커밋했고, 메모를 바로잡았다.
