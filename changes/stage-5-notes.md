# 5단계 기능 메모

## 5-1 (2026-12-17)

경로 앞부분 `backend/src/main/java/com/kompass/`는 `{main}`, `backend/src/test/java/com/kompass/`는 `{test}`로 줄인다.

### 정한 것

문서와 다르게 만든 것: 없음

문서에 없어 새로 정한 것 (모두 민수 확인):

- **복기와 응원글의 보이지 않는 글자:** 하루 코멘트와 같은 규칙이다. 이모지 잇기, 태그 글자, 줄바꿈은 허용하고 그 밖의 보이지 않는 글자는 400이다. `Texts.MULTILINE_VISIBLE_OR_EMOJI`를 쓴다. (`{main}/review/dto/WriteReviewRequest.java`)
- **글자 수 오류 문구:** 빈 칸과 최대 초과의 문구를 나눴다. 빈 칸은 `@NotEmpty`, 초과는 `@Size(max)`로 검사하고, 빈 글 하나에는 오류가 하나만 나온다.
  - 복기: "복기를 적어 주세요" / "복기는 2000자까지 쓸 수 있어요"
  - 하루 한마디: "하루 한마디를 적어 주세요" / "하루 한마디는 300자까지 쓸 수 있어요". 4단계 메모 4-1의 옛 문구 "하루 한마디를 1~300자로 적어 주세요"를 대신한다
  - 반려 사유: "반려 사유를 적어 주세요" / "반려 사유는 300자까지 쓸 수 있어요"
  - 목표: "목표를 적어 주세요" / "목표는 100자까지 쓸 수 있어요"
  - 할 일: "할 일을 적어 주세요" / "할 일은 30자까지 쓸 수 있어요"
  - 실명: "실명을 적어 주세요" / "실명은 20자까지 쓸 수 있어요"
  - 파일: `{main}/record/dto/SaveRecordRequest.java`, `{main}/plan/dto/RejectPlanRequest.java`, `{main}/plan/dto/CreatePlanRequest.java`, `{main}/user/dto/UpdateNameRequest.java`
- **오류 순서:** 한 칸에 오류가 둘이면 서버가 문구 글자 순으로 정렬한다. 그래서 실명이나 할 일이 너무 길면서 보이지 않는 글자도 섞이면, 앱에는 보이지 않는 글자 문구가 먼저 보인다. 두 문구 모두 맞는 안내라서 그대로 둔다. (`{main}/global/error/GlobalExceptionHandler.java`)
- **실명 칸 20자 제한:** 앱의 실명 칸도 다른 칸처럼 `maxLength`로 20자 넘게 입력되지 않게 했다. 그래서 앱의 초과 문구는 지웠다. 서버의 검사와 문구는 남긴다. (`app/app/(auth)/real-name.tsx`)
- **동시 제출:** 계획 행을 `PlanRepository.lockById`로 잡아 복기가 하나만 생긴다. 뒤에 온 요청은 409 `REVIEW_NOT_AVAILABLE`이다. (`{main}/review/service/ReviewService.java`, `{test}/review/service/ReviewServiceTest.java`)
- **Review 저장소:** `findReviewedAt`을 `PlanRepository`에서 `ReviewRepository`로 옮겼다. 쿼리는 그대로다. 코드에 있던 `TODO(5단계)`를 처리한 것이다. (`{main}/review/repository/ReviewRepository.java`, `{main}/coachee/service/CoacheeService.java`)
- **계획 응답의 review:** `PlanResponseAssembler`가 review를 채운다. 계획 하나를 만드는 경로에서만 부르므로 계획 수만큼 쿼리가 늘지 않는다. (`{main}/plan/service/PlanResponseAssembler.java`)
- **문서 반영:** 노션 API 명세 0장과 `docs/api-spec.md` 0장을 고쳤다. 보이지 않는 글자 규칙에 복기와 응원글을 더했고, 에러 응답 예시 문구를 "목표는 100자까지 쓸 수 있어요"로 바꿨다 (2026-12-17).

### 미룬 것

- **코치 알림 N4:** 복기를 내면 코치에게 가는 알림은 6단계에서 붙인다. `ReviewService`에 TODO가 있다.
- **응원글:** 계획 응답의 cheer는 아직 null이다. 5-2에서 채운다. (`{main}/plan/service/PlanResponseAssembler.java`)
- **복기 화면 글자 수 제한:** 복기 칸의 `maxLength` 2000은 5-4에서, 응원글 칸은 5-6에서 넣는다.
- **검수 선택 항목:** 토큰 없이 복기를 낼 때 401을 보는 테스트는 넣지 않았다. 다른 API와 같은 보안 설정을 쓴다. (`{test}/review/ReviewApiTest.java`)
