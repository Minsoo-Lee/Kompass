# 2단계 기능 메모

## 2-1 (2026-12-04)

경로 앞부분 `backend/src/main/java/com/kompass/`는 `{main}`, `backend/src/test/java/com/kompass/`는 `{test}`로 줄인다.

### 정한 것

문서와 다르게 만든 것: 없음

문서에 없어 새로 정한 것:

- **토큰에 담는 것:** 사용자 ID만 담는다. 역할과 가입 상태는 요청마다 DB에서 읽어, 승인과 탈퇴가 바로 반영된다. (`{main}/global/security/AccessTokenProvider.java`, `JwtAuthenticationFilter.java`)
- **`JWT_SECRET`:** 적힌 글자를 그대로 키로 쓴다(base64로 풀지 않음). 없거나 32바이트보다 짧으면 모든 환경에서 서버가 켜지지 않는다. 약한 키로 켜지는 것을 막기 위해서다. (`AccessTokenProvider.java`, `{main}/global/config/ProdEnvironmentCheck.java`, `.env.example`)
- **만료:** 봐주는 시간 없이 30분이 되는 순간 만료다. 만료 시각이 없는 토큰은 거절한다. (`AccessTokenProvider.java`)
- **공개 주소의 잘못된 토큰:** 무시하고 통과시킨다. 만료된 토큰을 단 채 갱신을 부를 수 있기 때문이다. (`JwtAuthenticationFilter.java`)
- **지운 사용자의 토큰:** 401 `UNAUTHORIZED`다. (`JwtAuthenticationFilter.java`)
- **코치 주소:** `/api/coach`와 그 아래는 메서드와 관계없이 모두 코치만 부른다(민수 결정). 새 코치 API의 권한을 빠뜨려도 안전하게 하기 위해서다. 없는 코치 주소를 피코칭자가 부르면 404가 아니라 403이다. (`{main}/global/security/SecurityConfig.java`)
- **표에 없는 다른 주소:** 승인된 사용자는 404, 승인 전 사용자는 403 `SIGNUP_NOT_APPROVED`다. (`SecurityConfig.java`)
- **HEAD 요청:** GET과 같은 권한이다. Spring이 HEAD에도 GET 코드를 실행하기 때문이다. (`SecurityConfig.java`)
- **코치의 탈퇴 요청:** 권한 규칙은 통과시킨다. `COACH_CANNOT_WITHDRAW`는 2-6의 서비스가 낸다. (`SecurityConfig.java`)
- **테스트 로그인 주소:** `local`과 `prod`를 함께 켜도 열지 않는다. (`SecurityConfig.java`)
- **테스트용 키:** 실행할 때마다 무작위로 만든다. 코드에 키를 적지 않기 위해서다. (`{test}/support/RandomJwtSecret.java`)
- **권한 테스트의 예외:** 업무 에러 3개(`INVALID_SOCIAL_TOKEN`, `INVALID_REFRESH_TOKEN`, 코치의 `COACH_CANNOT_WITHDRAW`)는 정한 주소에서만 봐준다(민수 결정). (`{test}/global/security/PermissionTest.java`)

1단계에서 미룬 "실제 토큰으로 401, 403 확인"은 실제 서버를 켜는 자동 테스트로 확인했다. (`{test}/global/security/AuthOverHttpTest.java`)

### 미룬 것

- **2-2:** 테스트 로그인 API 자체도 `prod`에서 만들어지지 않게 한다. 지금은 주소의 권한만 막았다. (`SecurityConfig.java`)
- **2-2부터:** `User`의 생성자와 나머지 getter는 필요할 때 더한다. (`{main}/user/domain/User.java`)
- **2-3, 2-6, 7단계:** 업무 에러 3개는 내는 API가 아직 없어, API가 생기면 확인한다. (`PermissionTest.java`)
- **3단계:** "본인 또는 코치"에서 본인의 계획인지는 서비스가 확인하고, 남의 계획이면 404로 답한다. (`SecurityConfig.java`)
- **시기를 정하지 않음:** `docs/architecture.md` 7장의 운영 환경 변수에 `JWT_SECRET`을 더할지 민수가 정한다.

## 2-2 (2026-12-04)

경로 앞부분 `{main}`, `{test}`는 2-1과 같다.

### 정한 것

문서와 다르게 만든 것: 없음

문서에 없어 새로 정한 것:

- **테스트 계정의 값:** 실명은 coach `테스트코치`, coachee1 `테스트일`, coachee2 `테스트이`다. 세 계정의 승인 시각은 2026-11-26 09:00이다. SQL과 자바의 값을 비교하려고 고정했다. (`backend/src/main/resources/db/local/R__dev_accounts.sql`, `{main}/auth/domain/DevAccount.java`)
- **테스트 계정 SQL:** 이름이 `R__`로 시작하는 반복 마이그레이션이다. V2, V3가 늘어도 순서가 어긋나지 않는다. 이미 있는 계정은 건드리지 않는다. (`R__dev_accounts.sql`)
- **`local`과 `prod`를 함께 켤 때:** 테스트 로그인도 계정 SQL도 쓰지 않는다. SQL 위치는 yaml이 아니라 설정 클래스에서 정한다. `application-local.yaml`에 적으면 함께 켰을 때도 읽히기 때문이다. (`{main}/global/config/DevAccountMigrationConfig.java`, `{main}/auth/service/DevLoginService.java`)
- **로컬 DB:** 테스트 계정이 들어간 DB에는 `local`로만 서버를 켤 수 있다. `prod`, `local`+`prod`, 프로필 없음은 Flyway가 시작을 막는다. 검수 때 임시 DB로 확인했다. (`R__dev_accounts.sql`)
- **`account` 검증:** 대소문자가 다르거나 앞뒤에 공백이 있으면 400이다. 깨진 JSON도 400이고 `fieldErrors`는 `[]`다. (`{main}/auth/dto/DevLoginRequest.java`)
- **동시 첫 로그인:** 나중 요청은 먼저 만든 행을 쓴다. 오류를 내지 않기 위해서다. (`{main}/user/repository/UserRepository.java`)
- **소프트 삭제된 계정:** 없는 것으로 보고 새로 만든다. (`UserRepository.java`)
- **리프레시 토큰:** 무작위 32바이트를 43자로 적은 값이다. (`{main}/auth/service/TokenService.java`)
- **로그:** 토큰이 담긴 객체를 글자로 바꿔도 토큰이 나오지 않는다. 로그인 응답은 실명도 숨긴다. (`{main}/auth/dto/IssuedTokens.java`, `LoginResponse.java`)

1단계에서 미룬 `token_hash`의 CHAR(64)는 엔티티에서 맞췄다. `V1__init.sql`은 그대로다. (`{main}/auth/domain/RefreshToken.java`)
2-1에서 미룬 "테스트 로그인이 `prod`에서 만들어지지 않게"는 끝냈다. 빈과 주소와 계정이 없는지 테스트로 확인한다. (`{test}/auth/DevLoginAbsentTest.java`)

### 미룬 것

- **2-5, 2-6 (추천, 민수가 정한다):** 로그인 도중 사용자 행이 지워지면 500이 날 수 있다. 코드를 읽고 찾았고 재현하지 않았다. (`{main}/user/service/UserRegistrationService.java`, `TokenService.java`)
- **7단계:** 소셜 로그인은 provider와 식별값만 받는 `findOrCreate`를 쓴다. `NewUser`를 받는 쪽은 코치도 만들 수 있다. (`UserRegistrationService.java`)
- **8단계:** Apple은 처음 가입인지 알아야 하는데 `findOrCreate`는 새로 만들었는지 알려 주지 않는다. (`UserRegistrationService.java`)
- **users에 필수 컬럼을 더할 때:** 사용자를 넣는 두 SQL도 함께 고친다. (`R__dev_accounts.sql`, `UserRepository.java`)
- **설정 파일을 새로 만들 때:** `application-xxx.yaml`을 검사 목록에 더한다. (`{test}/global/config/FlywayLocationsYamlTest.java`)

## 2-3 (2026-12-04)

경로 앞부분 `{main}`, `{test}`는 2-1과 같다.

### 정한 것

문서와 다르게 만든 것: 없음

문서에 없어 새로 정한 것:

- **빈 리프레시 토큰:** 칸이 없거나 null, 빈 값, 공백뿐이면 400 `VALIDATION_ERROR`다. 값은 있지만 DB에 없거나, 만료됐거나, 이미 쓴 토큰이면 401 `INVALID_REFRESH_TOKEN`이다(민수 결정). 12장이 두 가지로 읽혀 다른 API의 필수 칸과 맞췄다. 로그아웃의 refreshToken도 같다. (`{main}/auth/dto/RefreshRequest.java`, `LogoutRequest.java`)
- **로그아웃 대상:** 로그인한 본인의 행만 지운다. 지울 행이 없거나 남의 것이어도 204다(민수 결정). 두 번 눌러도 성공하고, 남의 로그인이나 알림을 끊을 수 없다. (`{main}/auth/service/LogoutService.java`, `{main}/notification/service/DeviceTokenService.java`)
- **동시 갱신:** 이전 행을 실제로 지운 요청 하나만 성공하고 나머지는 401이다. 조회한 뒤 지우면 둘 다 성공할 수 있기 때문이다. (`{main}/auth/service/TokenService.java`, `{main}/auth/repository/RefreshTokenRepository.java`)
- **사용자 행 잠금:** 갱신과 로그아웃은 토큰보다 사용자 행을 먼저 잡는다(`FOR KEY SHARE`). 동시에 사용자를 지울 때 DB 교착을 막기 위해서다. 행 삭제만 기다리게 하고 실명 입력과 승인은 막지 않는다. (`{main}/user/repository/UserRepository.java`의 `lockAgainstDelete`)
- **만료:** 만료 시각이 되는 순간부터 401이다. 2-1의 액세스 토큰과 같다. (`TokenService.java`)
- **지운 사용자:** 소프트 삭제됐거나 갱신 도중 지워진 사용자의 토큰은 401이다. (`TokenService.java`)
- **토큰 값:** 앞뒤 공백을 지우지 않는다. 숫자로 보내도 글자로 읽혀 401이다(민수 결정, 우리 앱은 글자만 보냄). (`RefreshRequest.java`)
- **expoPushToken:** 명세에서 선택이라 검증하지 않는다. 빈 값이나 10만 자도 204다. NUL 글자가 있으면 DB 오류를 피해 기기 삭제만 건너뛴다. (`DeviceTokenService.java`)
- **실패하면 되돌림:** 갱신에서 새 토큰 저장이 실패하면 이전 토큰도 남는다. 로그아웃에서 기기 삭제가 실패하면 리프레시 토큰도 남는다. (`{test}/auth/TokenRollbackTest.java`)
- **로그:** 요청 record를 글자로 바꿔도 토큰이 나오지 않는다. 갱신 응답은 2-2의 `IssuedTokens`를 그대로 쓴다. (`RefreshRequest.java`, `LogoutRequest.java`, `{main}/auth/dto/IssuedTokens.java`)
- **device_tokens 엔티티:** 로그아웃 삭제에 필요한 만큼만 만들었다. 생성자는 없다. (`{main}/notification/domain/DeviceToken.java`)

2-1에서 미룬 업무 에러 중 `INVALID_REFRESH_TOKEN`은 사용자 종류 5가지 모두 실제로 401을 받는 것을 확인했다. (`{test}/global/security/PermissionTest.java`)

### 미룬 것

- **2-7, 2-8 (앱):** 갱신과 로그아웃이 겹쳐 갱신이 먼저 끝나면, 로그아웃은 이전 토큰을 보내 새 토큰이 서버에 남는다. 앱은 갱신이 끝난 뒤 새 토큰으로 로그아웃한다. 로그아웃이 `TOKEN_EXPIRED`로 갱신된 뒤 다시 보낼 때도 본문의 refreshToken을 새 것으로 바꾼다. 코드를 읽고 찾았고 재현하지 않았다.
- **2-5, 2-6:** 2-2에서 미룬 "로그인 도중 사용자 삭제" 문제에 `lockAgainstDelete`를 쓸 수 있다. (`UserRepository.java`)
- **2-6, 7단계:** 남은 업무 에러 `COACH_CANNOT_WITHDRAW`(2-6), `INVALID_SOCIAL_TOKEN`(7단계)은 API가 생기면 확인한다. (`PermissionTest.java`)
- **6단계:** `PUT /api/devices`는 기기 행보다 `lockAgainstDelete`를 먼저 불러야 탈퇴와 교착이 나지 않는다(검수 추측). `DeviceToken` 생성자도 이때 더한다. (`DeviceToken.java`)
- **시기를 정하지 않음:** 만료된 refresh_tokens 행을 지우는 매일 04:00 정리 작업(api-spec 11장)은 만들지 않았다. 만료되거나 지운 사용자의 행은 거절만 하고 남는다.
- **확인하지 않음:** 수십 MB짜리 요청 본문.

## 2-4 (2026-12-10)

경로 앞부분 `{main}`, `{test}`는 2-1과 같다.

### 정한 것

문서와 다르게 만든 것: 없음

문서에 없어 새로 정한 것:

- **앞뒤 공백:** `strip`이 지우는 공백에 더해 NBSP(U+00A0, U+2007, U+202F) 같은 유니코드 공백도 앞뒤에서 지운다. 지운 뒤 빈 값이면 400 `VALIDATION_ERROR`다(민수 결정). NBSP 하나만 보내면 보이지 않는 실명이 저장됐기 때문이다. 가운데 공백은 그대로 둔다. (`{main}/user/dto/UpdateNameRequest.java`)
- **공백 지우는 방식:** 정규식이 아니라 앞뒤에서 한 글자씩 보는 반복문이다. 정규식은 가운데 공백 10만 개에 31초가 걸렸다(제곱 시간). 지금은 0.02초이고 이를 확인하는 테스트가 있다. (`UpdateNameRequest.java`, `{test}/user/UserApiTest.java`)
- **보이지 않는 글자:** 제어 글자, 폭 없는 글자, 한글 채움 글자, 줄/문단 구분은 400이고 사유는 "보이지 않는 글자는 쓸 수 없어요"다. (`UpdateNameRequest.java`)
- **숫자로 보낸 실명:** `123`처럼 숫자로 보내도 글자로 저장한다. 2-3의 refreshToken과 같다. (`UpdateNameRequest.java`)
- **동시 입력:** 상태가 NAME_REQUIRED일 때만 바꾸는 조건부 UPDATE라 한 요청만 성공하고 나머지는 409 `NAME_ALREADY_SET`이다. (`{main}/user/repository/UserRepository.java`의 `setNameIfRequired`, `{main}/user/service/UserService.java`)
- **에러 순서:** 실명이 이미 있는 사용자가 잘못된 값을 보내면 409보다 400이 먼저다. 문서에 순서가 없어 그대로 뒀다. (`UpdateNameRequest.java`)
- **지운 사용자:** 토큰 확인 뒤 지워진 사용자는 401 `UNAUTHORIZED`다. 2-3의 "지운 사용자의 토큰은 401"과 같다. (`UserService.java`)
- **로그:** 요청과 응답을 글자로 바꿔도 실명이 나오지 않는다. (`UpdateNameRequest.java`, `{main}/user/dto/UserResponse.java`)

### 미룬 것

- **6단계:** 실명 입력 뒤 코치에게 가는 N4(새 가입 요청) 알림. 자리에 TODO만 있다. (`UserService.java`)
- **시기를 정하지 않음 (민수 결정 대기):** 글자 수를 세는 단위. 지금은 Java의 UTF-16 단위라 이모지는 2자로 센다. DB VARCHAR(20)은 글자 단위라 DB에 들어갈 값도 400이 날 수 있다. 앱 키보드는 보통 완성형 한글을 보내서 실제 문제는 적을 것으로 본다. (`UpdateNameRequest.java`)
- **시기를 정하지 않음 (민수 결정 대기):** 서버 전체의 요청 본문 크기 제한. 지금은 없어서 아주 큰 본문도 읽는다. 추천은 출시 준비 때 정하는 것이다.
- **로컬 확인용:** 테스트 계정 SQL은 이미 있는 계정을 건드리지 않아, `newbie`에 실명을 넣은 뒤에는 서버를 다시 켜도 처음 상태로 돌아가지 않는다. 다시 확인하려면 DB에서 `dev-newbie` 행의 실명을 NULL로, 상태를 NAME_REQUIRED로 되돌린다. (`{main}/resources/db/local/R__dev_accounts.sql`)

## 2-5 (2026-12-11)

경로 앞부분 `{main}`, `{test}`는 2-1과 같다.

### 정한 것

문서와 다르게 만든 것: 없음

문서에 없어 새로 정한 것:

- **requestedAt:** 사용자 행을 만든 시각(`users.created_at`), 곧 처음 로그인한 시각이다. 실명을 낸 시각이 아니어서 실명을 늦게 낸 사람은 목록에서 실제보다 앞선다. 그 시각을 담을 칸이 없어 지금대로 두었다(민수 결정). (`{main}/user/dto/SignupResponse.java`)
- **목록 순서:** `created_at`이 이른 순, 같으면 id 순이다. 소프트 삭제된 사용자는 빠진다. (`{main}/user/repository/UserRepository.java`)
- **승인과 거절:** 조건부 UPDATE(`approveIfPending`)와 조건부 DELETE(`deleteIfPending`) 한 문장으로 처리한다. 바뀐 행이 없으면 행이 살아 있으면 409 `NOT_PENDING_SIGNUP`, 없으면 404 `NOT_FOUND`다. (`UserRepository.java`, `{main}/user/service/SignupService.java`)
- **404와 409:** 소프트 삭제된 사용자는 404, 코치 계정을 승인하거나 거절하면 409다. (`SignupService.java`)
- **동시 요청:** 거절이 먼저 끝나면 뒤의 승인은 404, 승인이 먼저 끝나면 뒤의 거절은 409, 승인 두 번은 409다. (`{test}/user/service/SignupServiceTest.java`)
- **교착:** 거절의 DELETE는 사용자 행부터 잠그고 딸린 행을 지운다. 갱신, 로그아웃, 발급도 사용자 행을 먼저 잡으므로(2-3) 순서가 같다. 승인은 key가 아닌 칸만 바꿔 `FOR KEY SHARE`와 부딪히지 않는다.
- **로그인 도중 삭제 (2-2에서 미룬 것, 민수 결정으로 여기서 고침):** 토큰 발급이 먼저 `lockAgainstDelete`로 사용자 행을 잡고, 이미 지워졌으면 500 대신 401 `UNAUTHORIZED`다. 찾기 또는 만들기에서 넣기를 건너뛴 뒤 다시 찾을 때 행이 없어도 401이다. 테스트 로그인이 지워진 계정을 다시 만드는 동작은 그대로다. (`{main}/auth/service/TokenService.java`, `{main}/user/service/UserRegistrationService.java`, `{test}/auth/TokenRaceTest.java`, `{test}/auth/DevLoginTest.java`)
- **로그:** 목록 응답을 글자로 바꿔도 실명이 나오지 않는다. 검수에서 찾아 고쳤다. (`SignupResponse.java`, `{test}/user/dto/SignupResponseTest.java`)
- **숫자가 아닌 userId:** 기존 처리 그대로 400 `VALIDATION_ERROR`다.
- **로컬 DB 초기화:** 직접 확인 전에 남은 데이터를 지우는 명령을 CLAUDE.md 명령어 목록에 넣었다(민수 결정). 다음 기능부터 확인 방법을 안내할 때 필요하면 이 명령을 첫 순서로 적는다. (`CLAUDE.md`)

### 미룬 것

- **6단계:** 승인 뒤 피코칭자에게 가는 N3(가입 승인) 알림. 자리에 TODO만 있다. (`SignupService.java`)
- **8단계:** 거절할 때 Apple 사용자의 토큰 철회. 자리에 TODO만 있다. (`SignupService.java`)
- **2-7 (앱):** 로그인 응답이 401 `UNAUTHORIZED`일 수 있게 됐다. 앱에서 어떻게 보여 줄지 정한다.
- **확인하지 않음:** `UserRegistrationService.java`의 새 401은 재현이 거의 안 돼 테스트가 없다. 발급 쪽 401은 `TokenRaceTest`로 시험했다.

## 2-6 (2026-12-11)

경로 앞부분 `{main}`, `{test}`는 2-1과 같다.

### 정한 것

문서와 다르게 만든 것: 없음

문서에 없어 새로 정한 것:

- **삭제 방식:** 승인된 피코칭자일 때만 지우는 조건부 DELETE(`deleteIfActiveCoachee`) 한 문장이다. 2-5의 `deleteIfPending`과 같다. 동시에 두 번 와도 한 번만 지운다. (`{main}/user/repository/UserRepository.java`)
- **지운 행이 없을 때:** 다시 읽어 에러를 고른다. 없거나 소프트 삭제된 사용자는 401 `UNAUTHORIZED`, 코치는 403 `COACH_CANNOT_WITHDRAW`, 그 밖은 403 `SIGNUP_NOT_APPROVED`다. 승인 전 사용자는 보안 설정이 먼저 막고, 서비스의 403은 대비다. (`{main}/user/service/UserService.java`)
- **탈퇴 뒤 같은 토큰:** 액세스 토큰으로 `/api/users/me`를 부르거나 다시 탈퇴하면 401 `UNAUTHORIZED`, 리프레시 토큰으로 갱신하면 401 `INVALID_REFRESH_TOKEN`이다. (`{test}/user/UserApiTest.java`)
- **갱신이나 로그인 도중 탈퇴:** 갱신과 발급이 `lockAgainstDelete`로 사용자 행을 먼저 잡으면 탈퇴는 기다렸다가 새 토큰까지 CASCADE로 지운다. 탈퇴가 먼저 끝나면 로그인은 401이다. 2-2에서 미룬 "로그인 도중 삭제 500"은 생기지 않는다. (`{test}/user/service/UserServiceTest.java`)
- **PermissionTest:** 표 테스트는 업무 에러를 허용만 하므로, 탈퇴는 역할별 실제 에러 코드를 따로 확인한다. 2-1에서 미룬 `COACH_CANNOT_WITHDRAW` 확인을 마쳤다. (`{test}/global/security/PermissionTest.java`)

### 미룬 것

- **8단계:** 탈퇴할 때 Apple 사용자의 토큰 철회. 자리에 TODO만 있다. (`UserService.java`)
- **3~5단계:** plans, daily_records 같은 테이블을 만들 때 FK에 `ON DELETE CASCADE`를 넣고 "탈퇴하면 함께 지워짐" 테스트를 더한다. 지금은 refresh_tokens, device_tokens만 확인했다.
- **2-8 (앱):** 설정 화면의 탈퇴 버튼과 한 번 더 확인.
- **확인하지 않음:** 실명 입력이나 승인과 동시에 탈퇴하는 경우. 코드를 읽고 문제없다고 판단했고 테스트는 없다.

## 2-7 (2026-12-11)

### 정한 것

문서와 다르게 만든 것: 없음

문서에 없어 새로 정한 것:

- **승인 뒤 화면:** prd F3는 "계획 작성 화면", api-spec 2장은 "ACTIVE → 홈"이다. api-spec을 따라 홈으로 보낸다(민수 결정). 3단계에서 계획이 없으면 홈이 계획 작성으로 이어지게 한다. (`app/src/routes.ts`)
- **로그인 401 문구:** 로그인 도중 계정이 지워져 401 `UNAUTHORIZED`가 오면, 서버 문구 "로그인이 필요해요" 대신 "잠시 후 다시 시도해 주세요"를 보여 준다. 서버는 그대로 두고 앱에서 바꿨다(민수 결정). (`app/app/(auth)/login.tsx`, `app/src/api/client.ts`의 `RETRY_LATER_MESSAGE`)
- **가입 거절 안내:** 거절된 사람이 대기 화면에서 앱을 다시 열면 401을 받고 설명 없이 로그인 화면으로 간다. 명세에 없어 안내를 만들지 않는다(민수 결정).
- **토큰 갱신:** 401 `TOKEN_EXPIRED`이면 한 번만 갱신하고 원래 요청을 다시 보낸다. 동시에 만료돼도 갱신은 하나만 돈다. 갱신 응답이 400/401이면 토큰을 지우고 로그인 화면으로 보내고, 연결 오류와 5xx는 토큰을 남긴다. (`app/src/api/client.ts`)
- **토큰 저장 순서:** 리프레시 토큰을 먼저 저장한다. 두 번째 저장만 실패해도 다음 갱신이 되게 하기 위해서다(검수에서 찾아 고침). (`app/src/api/tokens.ts`)
- **가입 대기 화면:** 처음 뜰 때와 앱이 다시 앞으로 올 때마다 내 정보를 읽어, 승인됐으면 홈으로 보낸다. 넘어가는 버튼은 없다. (`app/app/(auth)/signup-pending.tsx`)
- **실명 409 뒤:** 409 `NAME_ALREADY_SET` 뒤 내 정보 읽기까지 실패하면, 확인을 다시 누를 때 실명을 다시 보내지 않고 내 정보부터 다시 읽는다. 화면에 갇히지 않게 하기 위해서다(검수에서 찾아 고침). (`app/app/(auth)/real-name.tsx`)
- **첫 화면:** 토큰이 없으면 로그인, 있으면 내 정보를 읽어 상태에 맞는 화면으로 보낸다. 서버에 닿지 못하면 "잠시 후 다시 시도해 주세요"와 "다시 시도" 버튼을 보여 준다. (`app/app/index.tsx`)
- **글자 굵기:** fontWeight 600 이상은 Noto Sans KR Bold 파일로 바꾸고 fontWeight는 normal로 둔다. 안드로이드가 다른 글꼴로 바꾸지 않게 하기 위해서다(1단계 후속). (`app/src/components/AppText.tsx`)
- **서버 주소:** `EXPO_PUBLIC_API_URL`이 없으면 개발 모드에서만 `http://10.0.2.2:8080`을 쓰고, 출시 빌드는 시작할 때 오류를 낸다(1단계 후속). 아이폰 Expo Go로 확인할 때는 `app/.env`에 맥의 IP를 넣는다. (`app/src/api/client.ts`, `app/.env.example`)
- **뒤로가기:** 로그인 뒤 화면 이동은 앞 화면을 지우는 방식이라 로그인 화면으로 돌아갈 수 없다. 로그인 화면으로 가는 길은 2-8의 로그아웃이다.
- **새 라이브러리:** `expo-secure-store` ~58.0.4. 토큰을 안전한 저장소에만 두기 위해서다. (`app/package.json`, `app/app.json`)

### 미룬 것

- **2-8:** 로그아웃은 갱신이 끝난 뒤의 새 리프레시 토큰을 보내야 한다. 지금 `request`는 다시 보낼 때 처음 body를 그대로 보내, 로그아웃이 `TOKEN_EXPIRED`로 갱신된 뒤 다시 보내거나 진행 중인 갱신이 있으면 이전 토큰을 보낸다. 2-3에서 미룬 것의 남은 부분이다. (`app/src/api/client.ts`)
- **2-8:** 로그아웃이 생기기 전까지 에뮬레이터에서 계정을 바꾸려면 Expo Go 데이터를 지운다(`adb shell pm clear host.exp.exponent`).
- **시기를 정하지 않음 (낮음):** `real-name.tsx`와 `app/index.tsx`에 "잠시 후 다시 시도해 주세요"가 직접 적혀 있다. `RETRY_LATER_MESSAGE`로 바꿀 수 있다.
- **시기를 정하지 않음 (낮음):** 실명 409 뒤 내 정보 읽기가 실패하면 "다시 눌러 달라"는 안내 없이 409 문구만 보인다. (`app/app/(auth)/real-name.tsx`)
- **시기를 정하지 않음 (낮음):** 동시에 여러 요청이 로그아웃 처리되면 로그인 화면 이동이 여러 번 불린다. 같은 화면이라 해는 없다. (`app/src/api/client.ts`)
- **시기를 정하지 않음:** `npx expo install --check`가 2-7 전부터 있던 버전 차이 3개를 알린다: expo-status-bar 58.0.5→~58.0.6, react-native 0.88.1→0.88.2, react-native-screens 4.30.1→~4.31.0.
- **2-7 커밋에서 뺌:** `.claude/settings.json`(ask/deny 순서, ponytail 플러그인)과 `.gitignore`의 `*.hprof`. 2-7과 관계가 없어 커밋할지 따로 정한다.
- **확인하지 않음:** 실제 기기에서 동시 만료, 토큰 저장 중간 실패, 409 뒤 내 정보 읽기 실패. 코드로만 따라갔다. 아이폰 실명 입력칸의 글꼴 경고 여부(`real-name.tsx`의 `fontFamily`가 글꼴을 다 불러오기 전에도 붙음).
- **확인함:** 안드로이드 에뮬레이터와 아이폰 Expo Go에서 로그인, 실명 입력(한글 조합 포함), 가입 대기, 승인 뒤 홈 이동, 로그인 유지. 에뮬레이터에서 서버 꺼짐 시 다시 시도.

## 2-8 (2026-12-11)

### 정한 것

문서와 다르게 만든 것: 없음

문서에 없어 새로 정한 것:

- **들어가는 길:** 탭은 만들지 않고 빈 자리 화면에 버튼을 둔다. 피코칭자 홈에 "설정", 코치의 피코칭자 목록에 "가입 대기 N명"과 "설정"이다(민수 결정). prd F4의 "사용자 탭의 가입 대기 뱃지"는 이 버튼으로 대신한다. 대기 수는 목록 화면에 들어오거나 돌아올 때마다 다시 읽고, 읽지 못하면 숫자 없이 "가입 대기"만 보인다. (`app/app/(coachee)/home.tsx`, `app/app/(coach)/coachees.tsx`)
- **확인 창:** 거절과 탈퇴에만 띄운다. 승인은 바로 처리한다(민수 결정). 탈퇴 문구는 api-spec 2장에서 가져왔다. (`app/app/(coach)/signup-approval.tsx`, `app/app/settings.tsx`)
- **로그아웃 토큰:** `request`의 `makeBody` 선택지로 진행 중인 갱신이 끝나기를 기다리고, 보낼 때마다 그 순간 저장된 리프레시 토큰으로 본문을 만든다. 2-3, 2-7에서 미룬 문제를 이것으로 고쳤다. `makeBody`를 안 쓰는 요청은 전과 같다. (`app/src/api/client.ts`, `app/src/api/auth.ts`)
- **로그아웃 실패:** 서버가 꺼져 있는 등 응답이 실패해도 휴대폰의 토큰을 지우고 로그인 화면으로 간다. 서버의 리프레시 토큰은 만료될 때까지 남는다. (`app/src/api/auth.ts`)
- **탈퇴:** `getMe`의 역할이 COACHEE일 때만 버튼이 보이고, 읽는 중이거나 읽지 못하면 숨는다. 성공했을 때만 토큰을 지우고, 실패하면 서버 문구를 보여 주고 화면에 머문다. (`app/src/api/users.ts`, `app/app/settings.tsx`)
- **승인과 거절:** 처리 뒤 그 사람을 목록에서 뺀다. 409 `NOT_PENDING_SIGNUP`, 404 `NOT_FOUND`는 서버 문구를 보여 주고 목록을 다시 읽는다. 처리 중 두 번 누르기는 막는다. (`app/app/(coach)/signup-approval.tsx`, `app/src/api/signups.ts`)
- **요청 시각 표시:** "2026년 11월 25일 21:30 요청" 모양이다. 서버가 보낸 한국 시간 글자를 그대로 읽어 휴대폰 시간대와 관계없다. (`app/app/(coach)/signup-approval.tsx`)
- **뒤로 버튼:** 가입 승인과 설정 화면에만 위쪽 제목 줄을 켜서 뒤로 버튼(아이폰 ‹, 안드로이드 ←)을 보인다(민수 결정). 다른 화면은 꺼 둔다. 제목은 화면 안의 큰 글씨만 남겼다. 제목 줄이 있는 화면은 위쪽 안전 영역을 비우지 않는다. (`app/app/_layout.tsx`, `app/src/components/Screen.tsx`의 `header`)
- **로그인 화면으로 가기:** 로그아웃, 탈퇴, 로그인 끝남(401)은 모두 `goToLogin()`을 거친다. 쌓인 앞 화면을 닫고 로그인 화면으로 바꿔, 뒤로 가도 앞 화면이 나오지 않는다(민수 결정). 앱을 막 켰을 때의 `app/app/index.tsx`는 쌓인 화면이 없어 그대로 둔다. (`app/src/api/client.ts`)

### 미룬 것

- **4, 5단계:** 탭과 가입 대기 뱃지는 피코칭자 목록과 홈 화면을 만들 때 정한다. (`app/app/(coach)/coachees.tsx`, `app/app/(coachee)/home.tsx`)
- **6단계:** 로그아웃 때 이 기기의 `expoPushToken`을 함께 보낸다. (`app/src/api/auth.ts`)
- **시기를 정하지 않음 (낮음):** 설정 화면에서 내 정보 읽기가 실패하면 탈퇴 버튼이 숨은 채로 남고 다시 시도 버튼이 없다. 화면을 나갔다 들어오면 된다. (`app/app/settings.tsx`)
- **시기를 정하지 않음 (낮음):** 승인/거절 뒤 목록 다시 읽기까지 실패하면 예전 목록이 남고 "다시 시도" 버튼이 없다. (`app/app/(coach)/signup-approval.tsx`)
- **시기를 정하지 않음 (낮음):** 액세스 토큰 만료 순간에 다른 요청과 로그아웃이 겹치면, 갱신된 토큰이 로그아웃 뒤에 저장되어 다음 실행 때 자동 로그인될 수 있다. 코드를 읽고 찾았고 재현하지 않았다. (`app/src/api/client.ts`, `app/src/api/auth.ts`)
- **시기를 정하지 않음 (낮음):** 동시에 받은 401 여러 개로 `goToLogin`이 겹치면, 개발 모드에서만 POP_TO_TOP 경고 알림이 뜰 수 있다. 출시판에는 나오지 않고 이동 결과는 맞다. (`app/src/api/client.ts`)
- **제목 줄 화면에 입력 칸을 넣을 때:** `Screen`의 `KeyboardAvoidingView`에 제목 줄 높이(`keyboardVerticalOffset`)를 더해야 한다. (`app/src/components/Screen.tsx`)
- **확인함:** 민수가 보고의 직접 확인 순서(가입, 승인, 거절, 탈퇴, 로그아웃, 뒤로 버튼, 로그인 화면에서 뒤로 가기)대로 확인했다.

## 2단계 코드 리뷰 후속 (2026-12-12)

### 고친 것

- **앱 시작 무한 로딩:** 휴대폰 저장소에서 토큰을 읽다 실패하면 로딩만 계속 돌았다. 토큰 읽기를 오류 처리 안으로 옮겨 "잠시 후 다시 시도해 주세요"와 "다시 시도" 버튼이 나오게 했다. (`app/app/index.tsx`)
- **가입 요청 시각:** 가입 승인 목록의 `requestedAt`과 정렬이 첫 로그인 시각(`created_at`)을 써서, 실명을 늦게 낸 사람이 앞에 섰다. `users.name_created_at`(실명을 제출한 시각)을 추가하고 `requestedAt`과 정렬에 쓴다(민수 결정). 민수의 요청으로 Claude가 노션과 `docs/`(db-design users 표, api-spec `requestedAt`)를 고친 뒤 만들었다. 기존 행은 V2에서 `created_at`으로 채운다. (`V2__users_name_created_at.sql`, `UserRepository.java`, `SignupService.java`, `SignupResponse.java`, `db/local/R__dev_accounts.sql`)

### 미룬 것

- **시기를 정하지 않음 (낮음):** 실명 글자 수를 UTF-16 단위로 센다. 이모지나 드문 한자(CJK 확장 B)는 2자로 세어 20자 이하인데도 400 `VALIDATION_ERROR`가 날 수 있다. 서버는 `codePointCount`, 앱은 `[...realName].length`로 바꾸면 된다. (`backend/src/main/java/com/kompass/user/dto/UpdateNameRequest.java`, `app/app/(auth)/real-name.tsx`)
- 설정 화면 탈퇴 버튼이 숨은 채 남는 문제는 2-8 미룬 것에 이미 있다.
