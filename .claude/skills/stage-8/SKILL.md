---
name: stage-8
description: kompass 개발 8단계(배포 준비). Apple 로그인과 토큰 철회, 운영 설정, TestFlight 빌드
disable-model-invocation: true
---

# 8단계: 배포 준비

## 시작 전에 민수에게 확인할 것

- Apple 개발자 등록이 끝났는지, 누구 계정으로 했는지
- 운영 서버와 DB를 어디에 둘지 (아직 정하지 않았으면 여기서 멈추고 묻는다)
- 키와 비밀번호 값은 대화, 문서, 커밋에 쓰지 않는다

## 이전 단계에서 미룬 것 (이 단계에서 함께 처리)

- 운영 서버는 `prod` 프로필 하나로만 실행되게 한다 (`application-prod.yaml`)
- 앱에 `expo-system-ui`를 넣는다 (`app/package.json`)
- 실제 갤럭시(빌릴 수 있으면)에서 확인하고, 글꼴을 못 불러왔을 때 휴대폰 글꼴로 나오는지 확인한다 (`app/src/theme/FontProvider.tsx`)
- `npm audit` 경고가 남아 있으면 정리한다 (`changes/stage-1.md`)

## 먼저 읽을 것

- `docs/api-spec.md` 2장(apple, 탈퇴), 4장(거절)
- `docs/db-design.md`의 users.apple 관련 컬럼
- `docs/architecture.md`의 배포와 테스트 환경

## 기능 (순서대로, 기능 하나 끝날 때마다 테스트, 검수, 보고 뒤 멈추고 민수가 확인하면 커밋한다)

### 8-1. Apple 로그인 (서버)

- `POST /api/auth/apple`: identityToken을 Apple 공개키로 검증, 처음 가입이면 authorizationCode를 Apple `/auth/token`에서 리프레시 토큰으로 바꿔 암호화해 저장
- 테스트: 직접 만든 키로 서명한 토큰, Apple 응답은 가짜 서버로

### 8-2. Apple 토큰 철회

- 탈퇴와 가입 거절 때 Apple 사용자면 먼저 철회. 철회가 실패해도 삭제는 진행한다

### 8-3. 앱: Apple 버튼

- iOS에서만 Apple 로그인 버튼 (`expo-apple-authentication`)

### 8-4. 운영 설정

- `prod` 프로필 점검: 테스트 로그인 없음, Swagger 닫기 여부 민수에게 확인, 환경 변수 목록 정리(`.env.example`)
- 서버 배포 방법은 민수와 정한 대로

### 8-5. 앱 빌드 설정

- `eas.json`, 앱 이름과 아이콘, 번들 ID, 푸시 설정. 빌드 명령과 TestFlight 올리는 순서를 민수에게 안내한다 (실행은 민수가)

## 마지막 기능(8-5)이 끝나면

"8단계 완료"와 함께 TestFlight 내부 테스트 확인 목록: 아이폰에서 Apple, 카카오, 구글 로그인, 아이폰 푸시, 전체 흐름 한 번. 외부 테스트는 내부 확인 뒤
