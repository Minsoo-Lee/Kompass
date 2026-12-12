-- 가입 요청 시각은 첫 로그인 시각이 아니라 실명을 제출한 시각이다 (docs/db-design.md users)
ALTER TABLE users ADD COLUMN name_created_at TIMESTAMPTZ NULL;

-- 이미 실명을 낸 사람은 제출 시각을 알 수 없어 행을 만든 시각으로 채운다
UPDATE users SET name_created_at = created_at WHERE status <> 'NAME_REQUIRED';
