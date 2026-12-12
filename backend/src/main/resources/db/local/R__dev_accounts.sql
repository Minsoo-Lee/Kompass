-- 테스트 계정 (docs/api-spec.md 14장). local이면서 prod가 아닐 때만 읽는다
-- 값은 DevAccount.java와 같아야 한다. 이미 있는 계정은 건드리지 않는다

INSERT INTO users (role, status, real_name, provider, provider_user_id, approved_at, name_created_at, created_at, updated_at)
VALUES
    ('COACH', 'ACTIVE', '테스트코치', 'KAKAO', 'dev-coach', '2026-11-26T09:00:00+09:00', now(), now(), now()),
    ('COACHEE', 'ACTIVE', '테스트일', 'KAKAO', 'dev-coachee1', '2026-11-26T09:00:00+09:00', now(), now(), now()),
    ('COACHEE', 'ACTIVE', '테스트이', 'KAKAO', 'dev-coachee2', '2026-11-26T09:00:00+09:00', now(), now(), now()),
    ('COACHEE', 'NAME_REQUIRED', NULL, 'KAKAO', 'dev-newbie', NULL, NULL, now(), now())
ON CONFLICT (provider, provider_user_id) WHERE deleted_at IS NULL DO NOTHING;
