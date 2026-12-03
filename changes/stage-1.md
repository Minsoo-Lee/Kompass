# 1단계: 처음 계획과 달라진 것

정리한 날짜: 2026-12-03

비교한 커밋: `02534b0`(1-1), `de9c5a4`(1-2), `77e1d59`(1-3), `0dc66d3`(1-4).
테이블과 칸 구성, 에러 코드 22개, 문서에 정한 주요 버전은 문서와 같다.

## 1. 문서와 다르게 만든 것

- **Swagger:** 1단계 프롬프트는 "연다"이지만 운영에서는 닫았다. API 목록을 밖에 보이지 않기 위해서다. (`backend/src/main/java/com/kompass/global/security/SecurityConfig.java`, `backend/src/main/resources/application-prod.yaml`)
- **`fieldErrors`:** API 명세 0장은 `VALIDATION_ERROR`일 때만이지만, 다른 에러에도 빈 목록 `[]`을 보낸다. 응답 모양을 늘 같게 하기 위해서다. (`backend/src/main/java/com/kompass/global/error/ErrorResponse.java`)
- **`VALIDATION_ERROR`:** 깨진 JSON, 405, 415에도 쓰고, 이때 `fieldErrors`는 비어 있다. 새 에러 코드를 만들지 않기 위해서다. (`backend/src/main/java/com/kompass/global/error/ErrorCode.java`, `GlobalExceptionHandler.java`)
- **에러 형식 하나로 통일:** Spring에 닿기 전에 Tomcat이 거절한 요청은 HTML 400으로 나간다. 앱의 정상 요청에서는 드물어 그대로 두었다. (기준: `.claude/rules/backend.md`)
- **아이폰 확인:** 아키텍처 8장은 미러링이지만 아이폰에서 직접 봤다. QR 코드를 아이폰 카메라로 찍어야 해서다. (기준: `docs/architecture.md`)

## 2. 문서에 없어서 새로 정한 것

### DB와 설정

- **`.env` 읽기:** local에서만 자동으로 읽는다. 운영과 테스트는 읽지 않는다. (`backend/src/main/resources/application-local.yaml`)
- **운영 환경 변수:** `POSTGRES_HOST`, `POSTGRES_PORT`, `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`. 하나라도 없거나 비면 서버가 켜지지 않는다. (`backend/src/main/java/com/kompass/global/config/ProdEnvironmentCheck.java`, `.env.example`)
- **로컬 DB 접속:** 이 맥에서만 접속할 수 있다. 컨테이너 이름은 `kompass-db`다. (`docker-compose.yml`)
- **빈 값:** 문서에 NULL이라고 적힌 칸과 `deleted_at`만 비울 수 있다. (`backend/src/main/resources/db/migration/V1__init.sql`)
- **추가 제약:** 문서에 CHECK가 없는 값(주 수 4, 12, 20 등)은 DB에서 막지 않는다. (`V1__init.sql`)

### 백엔드

- **버전:** Spring Boot 4.2.0, springdoc 3.2.1, Gradle 9.9.3. (`backend/build.gradle.kts`, `backend/gradle/wrapper/gradle-wrapper.properties`)
- **에러 문구:** 22개를 새로 쓰고 설정 파일이 아닌 코드 안에 둔다. (`backend/src/main/java/com/kompass/global/error/ErrorCode.java`)
- **없는 주소:** 404 `NOT_FOUND`로 답한다. 로그인하지 않았으면 401이 먼저 나온다. (`backend/src/main/java/com/kompass/global/error/`, `SecurityConfig.java`)
- **이름 없는 검증 오류:** 특정 칸의 오류가 아니면 `fieldErrors`에 넣지 않는다. (`GlobalExceptionHandler.java`)
- **시각:** 만든 시각과 고친 시각은 `Clock` 빈에서 구해 마이크로초까지 저장하고, 응답에서는 소수점 초를 버린다. (`backend/src/main/java/com/kompass/global/entity/JpaAuditingConfig.java`, `backend/src/main/java/com/kompass/global/config/JacksonConfig.java`)
- **기본 사용자:** Spring Security가 자동으로 만드는 사용자와 비밀번호를 껐다. (`backend/src/main/java/com/kompass/KompassApplication.java`)
- **주석:** 클래스마다 한 줄 설명을 단다. (`backend/src/main/java/`)

### 앱

- **버전:** Expo 58.1.1, React Native 0.88.1, React 19.3.0, TypeScript 6.0.3. (`app/package.json`, `app/package-lock.json`)
- **`react-dom`:** `npm ci` 설치 오류를 막으려고 넣었다. (`app/package.json`)
- **대기 시간:** 서버를 10초까지 기다린다. (`app/src/api/client.ts`)
- **이상한 응답:** "잠시 후 다시 시도해 주세요"를 오류 문구로 쓴다. (`app/src/api/client.ts`)
- **색과 글꼴:** `src/theme`에 둔다. 글꼴은 굵기 두 개이고, 못 불러오면 휴대폰 글꼴을 쓴다. (`app/src/theme/`)
- **화면 주소:** 단어를 `-`로 잇고, 첫 화면은 로그인이다. (`app/app/`, `app/app/index.tsx`)
- **아이폰 Expo Go:** 맥과 아이폰이 같은 Expo 계정으로 로그인해야 한다. (관련 파일 없음)

## 3. 나중 단계로 미룬 것

### 2단계

- 모르는 에러 코드가 와도 서버 문구를 보여 준다. (`app/src/api/client.ts`)
- 에뮬레이터용 서버 주소는 개발 중에만 쓴다. (`app/src/api/client.ts`)
- 화면에서 글자 굵기를 바꿔도 글꼴이 맞게 나오게 한다. (`app/src/components/AppText.tsx`)
- 실제 토큰으로 401, 403을 확인하고, 휴대폰에서 10초 제한을 확인한다. (`SecurityErrorResponder.java`, `app/src/api/client.ts`)
- `token_hash`의 CHAR(64)를 엔티티와 맞춘다. (`V1__init.sql`)
- 앱의 토큰 처리와 `src/auth`를 만든다. (`docs/architecture.md` 5장)
- 가입 승인 전에도 토큰 갱신을 허용한다. API 명세 0장을 따르기로 민수가 정했다. (`docs/api-spec.md`)

### 2단계부터 계속

- 입력 검증마다 한국어 문구를 넣는다. (`GlobalExceptionHandler.java`)
- 조회할 때 `deleted_at`이 있는 행을 뺀다. (`backend/src/main/java/com/kompass/global/entity/SoftDeleteEntity.java`)
- 화면을 완성할 때마다 아이폰과 작은 에뮬레이터에서 본다. (`app/app/`)

### 3단계

- 할 일 목록에서 오류가 난 칸의 이름을 정한다. (`GlobalExceptionHandler.java`)

### 4단계

- 같은 기록을 다시 저장해도 `updatedAt`을 바꾼다. (`backend/src/main/java/com/kompass/global/entity/TimeBaseEntity.java`)
- 빈 한마디를 빈 문자열로 저장한다. (`docs/api-spec.md` 7장)

### 7단계 전

- 앱을 여는 전용 주소(`scheme`)와 앱 ID를 정한다. (`app/app.json`)

### 8단계(배포 준비)와 출시 전

- 서버는 `prod` 프로필 하나로만 실행한다. (`application-prod.yaml`)
- 앱에 `expo-system-ui`를 넣는다. (`app/package.json`)
- 실제 갤럭시(빌릴 수 있으면)와 글꼴을 못 불러왔을 때를 확인한다. (`app/src/theme/FontProvider.tsx`)

### 시기를 정하지 않음

- `npm audit` 중간 등급 경고 3건. Expo가 고치기를 기다린다. (`app/package-lock.json`)
- 이름 없는 검증 오류를 알리는 방법. 필요할 때 정한다. (`GlobalExceptionHandler.java`)

## 민수가 정해야 할 것

1. 1번의 앞 네 항목(Swagger, `fieldErrors`, `VALIDATION_ERROR`, Tomcat 400)을 문서에도 적을지.
2. 토큰 갱신이 빠진 두 곳을 고칠지: `docs/api-spec.md` 13장 1번, `docs/prd.md` 6장 "권한". 0장대로 가기로 했으므로 둘 다 "토큰 갱신"을 더하는 것을 추천한다.
