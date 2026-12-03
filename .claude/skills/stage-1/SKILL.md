---
name: stage-1
description: kompass 개발 1단계(뼈대). 로컬 DB, 백엔드와 앱 프로젝트, 공통 부품을 만든다
disable-model-invocation: true
---

# 1단계: 뼈대

이 단계에서는 기능 API 없이, 앞으로 모든 기능이 올라갈 바탕을 만든다.

## 먼저 읽을 것

- `CLAUDE.md`, `.claude/rules/backend.md`, `.claude/rules/app.md`
- `docs/architecture.md` 전체
- `docs/db-design.md` 전체 (테이블을 이 단계에서 모두 만든다)
- `docs/api-spec.md` 0장(공통 규칙)과 12장(에러 코드)

## 기능 (순서대로, 기능 하나 끝날 때마다 테스트, 검수, 보고 뒤 멈추고 민수가 확인하면 커밋한다)

### 1-1. 로컬 DB

- 저장소 맨 위에 `docker-compose.yml`: PostgreSQL 18, 포트 5432, 데이터는 이름 있는 볼륨, 시간대 Asia/Seoul
- DB 이름, 사용자, 비밀번호는 `.env`에서 읽는다. `.env.example`에 키 이름만 적는다
- `.env`는 민수가 `.env.example`을 복사해 직접 만든다 (Claude Code는 `.env`를 읽거나 쓸 수 없게 막혀 있다). 만들 차례가 되면 민수에게 알려 주고 기다린다
- 확인: `docker compose up -d` 뒤 `docker compose ps`에서 healthy

### 1-2. 백엔드 프로젝트

- `backend/`: Spring Boot 4.2.x, Java 25, Gradle Kotlin DSL, 패키지 `com.kompass`
- 의존성: Web, Security, Data JPA, Validation, Flyway(+PostgreSQL 모듈), PostgreSQL 드라이버, OAuth2 Resource Server, Actuator, springdoc-openapi, Testcontainers(PostgreSQL), Spring Boot Test
- 프로필 `local`, `prod`. 접속 정보와 비밀 값은 환경 변수로 받는다
- JVM과 DB 연결 시간대 Asia/Seoul, `Clock` 빈(Asia/Seoul) 하나
- 보안 설정은 일단 `/actuator/health`와 Swagger 화면만 열고 나머지는 막는다 (세션 STATELESS)
- 확인: `./gradlew bootRun --args='--spring.profiles.active=local'` 뒤 `/actuator/health`가 UP

### 1-3. 공통 부품과 DB 테이블

- `global/entity`: `TimeBaseEntity`(created_at, updated_at), `SoftDeleteEntity`(+ deleted_at)
- `global/error`: `docs/api-spec.md` 12장의 에러 코드 22개를 담은 enum, 비즈니스 예외, 전역 예외 처리기. 응답은 `{ code, message, fieldErrors }` 하나로 통일. 검증 실패는 400 `VALIDATION_ERROR` + fieldErrors
- 날짜는 `"2026-11-25"`, 시각은 `"2026-11-25T21:30:00+09:00"`로 나가게 Jackson 설정
- Flyway `V1__init.sql`: `docs/db-design.md`의 테이블 10개 전부. CHECK 제약, ON DELETE CASCADE, 소프트 삭제 테이블의 부분 유니크 인덱스(`WHERE deleted_at IS NULL`)까지
- 테스트: Testcontainers PostgreSQL 18로 애플리케이션이 뜨고 마이그레이션이 적용되는지, 전역 예외 처리기가 정해진 형식으로 답하는지

### 1-4. 앱 프로젝트

- `app/`: Expo SDK 58, TypeScript(strict), Expo Router
- 폴더: `docs/architecture.md` 5장대로. `(auth)`, `(coachee)`, `(coach)` 그룹과 `settings.tsx`
- 화면은 아직 이름만 보이는 빈 화면으로 둔다 (공통 4개, 피코칭자 6개, 코치 5개)
- 색과 글꼴 상수: `.claude/rules/app.md`의 색, Noto Sans KR
- `src/api/client.ts`: 서버 주소를 환경 변수(`EXPO_PUBLIC_API_URL`)로 받는 기본 클라이언트. 안드로이드 에뮬레이터 기본값은 `http://10.0.2.2:8080`. 토큰 처리는 2단계에서 붙인다
- 확인: `npx tsc --noEmit` 통과, 에뮬레이터에서 첫 화면이 뜬다

## 하지 말 것

- API 기능(로그인, 계획 등)은 만들지 않는다. 2단계부터다
- `docs/`의 문서를 고치지 않는다. 맞지 않는 곳이 있으면 멈추고 민수에게 묻는다

## 마지막 기능(1-4)이 끝나면

"1단계 완료"와 함께 민수가 확인할 순서를 알려 준다: DB 켜기, 서버 실행과 health 확인, Swagger 화면 주소, 에뮬레이터와 아이폰 Expo Go에서 앱 띄우기
