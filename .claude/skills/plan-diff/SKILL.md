---
name: plan-diff
description: 단계를 마친 뒤 처음 계획(docs/, CLAUDE.md, 단계 프롬프트)과 달라진 것을 정리한다
argument-hint: "[단계 번호]"
disable-model-invocation: true
---

# $ARGUMENTS단계: 처음 계획과 달라진 것

단계 번호가 없거나 `.claude/skills/stage-$ARGUMENTS/SKILL.md`가 없으면, 추측하지 말고 민수에게 단계 번호를 묻고 멈춘다.

정리한 내용을 `changes/stage-$ARGUMENTS.md`에 저장한다. 그 밖의 파일은 고치지 않는다.
저장한 뒤 민수에게 같은 내용을 짧게 보여 주고, 파일 경로를 알려 준다.

## 비교 기준

- `docs/` 문서 (prd, db-design, api-spec, architecture)
- `CLAUDE.md`, `.claude/rules/`
- `.claude/skills/stage-$ARGUMENTS/SKILL.md`
- `changes/stage-$ARGUMENTS-notes.md` (있으면): 기능마다 적어 둔 정한 것과 미룬 것
- 이 단계에서 만든 커밋들: `git log`의 커밋을 단계 프롬프트의 기능 목록과 맞춰 고른다. 커밋 제목에는 단계 번호가 없다. 어느 단계인지 분명하지 않은 커밋은 민수에게 묻는다

## 세 가지로 나눠서 알려 준다

1. 문서와 다르게 만든 것: 무엇을, 왜 바꿨는지
2. 문서에 없어서 새로 정한 것: 설정 방법, 환경 변수, 버전, 파일 위치 등
3. 나중 단계로 미룬 것: 무엇을, 몇 단계에서 할지

## 형식

- 파일 맨 위에 `# $ARGUMENTS단계: 처음 계획과 달라진 것`과 정리한 날짜를 적는다
- 같은 파일이 이미 있으면 덮어쓴다
- 항목마다 한두 줄로, 관련 파일 경로를 함께 적는다
- 해당하는 것이 없으면 "없음"이라고 적는다
- 민수가 정해야 할 것이 있으면 마지막에 따로 모아 적는다
