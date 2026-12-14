-- 마지막으로 제출한 시각. 재제출은 같은 행을 고치므로 created_at과 따로 둔다 (docs/api-spec.md GET /api/coach/plans/pending)
ALTER TABLE plans ADD COLUMN submitted_at TIMESTAMPTZ NULL;

-- 이미 있는 계획은 재제출 시각을 알 수 없어 행을 만든 시각으로 채운다
UPDATE plans SET submitted_at = created_at;

ALTER TABLE plans ALTER COLUMN submitted_at SET NOT NULL;
