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
