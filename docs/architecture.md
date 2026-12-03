# 아키텍처

kompass가 어떤 부품으로 이뤄지고 어떻게 연결되는지 정리한 문서다.

작성일: 2026.11.26 / 상태: 2026.11.26 확정 / 노션에서 옮긴 날: 2026.11.27

## 1. 전체 구조

```mermaid
flowchart LR
  subgraph Phone[휴대폰]
    App[kompass 앱<br/>Expo, React Native]
  end
  subgraph Home[민수의 홈서버]
    Proxy[리버스 프록시<br/>HTTPS]
    API[Spring Boot 서버]
    DB[(PostgreSQL)]
  end
  subgraph Ext[바깥 서비스]
    Kakao[카카오<br/>사용자 정보 API]
    Keys[구글, Apple<br/>공개키]
    Push[Expo 푸시 서비스]
    Store[APNs, FCM]
  end
  App -- "HTTPS, JSON" --> Proxy --> API --> DB
  API -- "회원번호 확인" --> Kakao
  API -- "ID 토큰 검증" --> Keys
  API -- "알림 보내기" --> Push --> Store --> App
```

- 앱은 서버와만 이야기한다. DB나 바깥 서비스에 직접 붙지 않는다 (소셜 로그인 화면은 예외. 앱이 카카오, 구글, Apple의 로그인 창을 열고 토큰만 받아 서버에 넘긴다)
- 서버는 상태를 들고 있지 않는다. 로그인 상태는 JWT로, 그 밖의 모든 데이터는 PostgreSQL에 둔다
- 알림은 서버 → Expo 푸시 서비스 → 아이폰(APNs)과 갤럭시(FCM) 순서로 간다

## 2. 버전

2026.11.26에 확인한 최신 안정 버전 기준이다. 1단계에서 실제로 넣은 버전을 함께 적는다 (2026.12.3).

| 항목 | 버전 | 이유 |
| --- | --- | --- |
| Java | 25 (LTS) | 지금의 장기 지원 버전. Spring Boot 4가 지원한다 |
| Spring Boot | 4.2.x (실제 4.2.0) | 2026.11.19 출시. 무료 지원이 2027년 12월까지라 4.1(2027년 7월까지)보다 길다 |
| 빌드 도구 | Gradle (Kotlin DSL), 실제 9.9.3 | Spring Initializr 기본값 |
| PostgreSQL | 18 | 19가 2026.11.19에 나왔지만 막 나와서, 검증된 18을 쓴다 |
| Expo SDK | 58 (실제 58.1.1, React Native 0.88.1, React 19.3.0) | 2026.10.15 출시. React Native 0.88, iOS 27 지원 |
| 앱 언어 | TypeScript (실제 6.0.3) | |
| springdoc-openapi | 3.2.1 | Spring Boot 4.2와 맞는 버전 |

- 라이브러리의 정확한 버전은 개발 1단계에서 이 버전들과 맞는 것으로 고른다

## 3. 저장소 구조

GitHub 저장소 하나에 백엔드와 앱을 함께 둔다.

```text
kompass/
├── CLAUDE.md              Claude Code 공통 규칙
├── .claude/
│   ├── rules/             백엔드, 앱 규칙
│   └── agents/            서브에이전트 3개
├── docs/                  설계 문서
├── docker-compose.yml     로컬 PostgreSQL
├── backend/               Spring Boot
└── app/                   Expo
```

## 4. 백엔드

### 쓰는 것

| 역할 | 쓰는 것 |
| --- | --- |
| API | Spring Web (MVC) |
| 인증과 권한 | Spring Security. JWT 발급과 검증, 구글과 Apple ID 토큰 검증은 Spring Security OAuth2 Resource Server(Nimbus)로 한다. 세션은 끄고(STATELESS) 직접 만든 JWT 필터로 요청마다 사용자를 확인한다 |
| DB 접근 | Spring Data JPA (Hibernate) |
| DB 테이블 만들기와 변경 | Flyway. 테이블은 SQL 파일로 만들고, JPA가 테이블을 자동으로 만들지 않게 한다(`ddl-auto: validate`). 부분 인덱스(`WHERE deleted_at IS NULL`)도 여기서 만든다 |
| 입력 검증 | Bean Validation (글자 수, 범위) |
| 바깥 API 호출 | RestClient (카카오 사용자 정보, Expo 푸시, Apple 토큰) |
| 예약 작업 | `@Scheduled` (N1, N2 알림, 만료 토큰 정리) |
| API 문서 | springdoc-openapi (Swagger 화면). `docs/api-spec.md`와 비교할 때 쓴다. 로컬에서만 열고 운영(prod)에서는 닫는다 (2026.12.3) |
| 테스트 | JUnit 5, Spring Boot Test, Testcontainers(PostgreSQL). 테스트도 실제 PostgreSQL로 돌린다 |

### 패키지 구조

기능별로 나눈다. API 명세의 묶음과 거의 같다. 코치 전용 API도 그 기능의 패키지에 둔다 (예: 계획 승인은 plan).

```text
com.kompass
├── global/          공통
│   ├── config/      설정 (시간대, Jackson 등)
│   ├── security/    Spring Security 설정, JWT 필터, 권한 규칙
│   ├── error/       에러 코드, 예외, 에러 응답 (API 명세 12장)
│   └── entity/      TimeBaseEntity, SoftDeleteEntity
├── auth/            로그인, 토큰 갱신, 로그아웃, 테스트 로그인 (묶음 1)
│   └── social/      카카오, 구글, Apple 확인
├── user/            내 정보, 실명, 탈퇴, 가입 승인 (묶음 1의 탈퇴, 2, 3)
├── plan/            계획, 계획 승인과 반려 (묶음 4, 5)
├── record/          하루 기록 (묶음 6)
├── review/          복기와 응원글 (묶음 7)
├── coachee/         코치의 피코칭자 보기 (묶음 8)
└── notification/    알림 기기, Expo 푸시 보내기, 예약 알림 (묶음 9, 서버 작업)
```

- 기능 패키지 안은 controller, service, repository, domain(엔티티), dto로 나눈다
- 계획 단계(phase) 계산은 plan 패키지의 한 곳에서만 한다. 다른 기능은 그것을 불러 쓴다
- "오늘"은 `Clock` 빈 하나에서만 구한다. 테스트에서 날짜를 바꿔 시험할 수 있게 하려는 것이다

## 5. 앱

### 쓰는 것

| 역할 | 쓰는 것 |
| --- | --- |
| 화면 이동 | Expo Router (파일 이름이 곧 화면 주소) |
| 토큰 저장 | expo-secure-store (아이폰 Keychain, 갤럭시 Keystore) |
| 알림 | expo-notifications |
| 소셜 로그인 | 카카오, 구글은 각 서비스의 React Native 라이브러리, Apple은 expo-apple-authentication. 어떤 라이브러리인지는 7단계 전에 정한다 |
| 서버 호출 | fetch를 감싼 API 클라이언트 하나. 토큰을 붙이고, 401 `TOKEN_EXPIRED`가 오면 자동으로 갱신한 뒤 다시 보낸다 |

### 폴더 구조

```text
app/
├── app/                   화면 (Expo Router)
│   ├── (auth)/            로그인, 실명 입력, 가입 승인 대기
│   ├── (coachee)/         피코칭자 화면 6개
│   ├── (coach)/           코치 화면 5개
│   └── settings.tsx       설정
└── src/
    ├── api/               API 묶음별 호출 함수
    ├── types/             API 명세의 공통 응답 모양 (User, Plan 등)
    ├── components/        공통 화면 부품
    └── auth/              토큰 보관과 로그인 상태
```

- 화면 모양은 화면 설계 캔버스를 따른다 (색, 글꼴, 간격)

## 6. 로그인 흐름 예시 (카카오)

```mermaid
sequenceDiagram
  participant U as 앱
  participant K as 카카오
  participant S as kompass 서버
  participant D as PostgreSQL
  U->>K: 카카오 로그인
  K-->>U: 카카오 액세스 토큰
  U->>S: POST /api/auth/kakao
  S->>K: 사용자 정보 요청
  K-->>S: 회원번호
  S->>D: 사용자 찾기, 없으면 만들기
  S->>D: 리프레시 토큰 해시 저장
  S-->>U: 액세스 토큰, 리프레시 토큰, user
  U->>U: 토큰을 SecureStore에 저장
```

## 7. 환경

| 항목 | 로컬 개발 (맥) | 운영 (홈서버) |
| --- | --- | --- |
| 서버 | Gradle로 실행 | Docker 컨테이너 |
| DB | docker-compose의 PostgreSQL 18 | Docker의 PostgreSQL 18, 데이터는 볼륨에 |
| 주소 | http://localhost:8080 | https://새 도메인 (리버스 프록시가 HTTPS 처리) |
| 앱 | 안드로이드 에뮬레이터(Medium_Phone), 아이폰 Expo Go | TestFlight, Play 내부 테스트 (EAS Build) |
| 설정 | Spring 프로필 local | Spring 프로필 prod |

- 시간대: 서버(JVM)와 DB 모두 Asia/Seoul. 시각은 TIMESTAMPTZ
- 비밀 값(JWT 서명 키, DB 비밀번호, 카카오와 구글 설정, Apple 키, Apple 토큰 암호화 키)은 환경 변수로만 넣는다. 코드, 문서, 저장소에 적지 않는다
- 에뮬레이터에서 맥의 로컬 서버는 `http://10.0.2.2:8080`으로 접근한다. 아이폰 Expo Go는 같은 와이파이의 맥 IP로 접근한다
- 앱의 서버 주소는 `app/.env`의 `EXPO_PUBLIC_API_URL`로 정한다. 개발 중에 비우면 에뮬레이터 주소를 쓴다. 출시용 앱은 주소가 없으면 실패한다. 이 값은 앱에 그대로 들어가므로 비밀 값을 넣지 않는다 (2026.12.3)
- 로컬 서버는 저장소 맨 위의 `.env`를 직접 읽는다 (`application-local.yaml`). 운영과 테스트는 `.env`를 읽지 않는다 (2026.12.3)
- 운영 서버의 DB 환경 변수: `POSTGRES_HOST`, `POSTGRES_PORT`, `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`. 하나라도 없거나 비면 서버가 켜지지 않는다 (2026.12.3)
- 로컬 DB는 `docker-compose.yml`의 `kompass-db` 컨테이너이고, 이 맥에서만 접속할 수 있다. DB 이름, 사용자, 비밀번호는 처음 켤 때만 적용된다 (2026.12.3)
- 운영 배포 방법(리버스 프록시 종류, 인증서, 백업)은 배포 단계에서 정한다

## 8. 테스트 환경

| 무엇 | 어디서 |
| --- | --- |
| 기능 전부, 카카오와 구글 로그인, 알림 | 맥의 안드로이드 에뮬레이터 (Google Play 포함) |
| 기능 전부, 아이폰 화면 모양, Apple 로그인 기본 흐름 | 실제 아이폰의 Expo Go. 아이폰 카메라로 QR 코드를 찍어야 해서 아이폰에서 직접 본다. 맥과 아이폰이 같은 Expo 계정으로 로그인해야 한다 (2026.12.3 바뀜, 원래 iPhone 미러링) |
| 아이폰의 카카오와 구글 로그인, 우리 앱의 Apple 로그인, 아이폰 알림 | 배포 준비 때 TestFlight 내부 테스트 |
