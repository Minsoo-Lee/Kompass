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
