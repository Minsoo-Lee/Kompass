-- docs/db-design.md의 테이블 10개
-- 소프트 삭제하는 테이블의 UNIQUE는 지우지 않은 행에만 적용되는 부분 유니크 인덱스다

CREATE TABLE users (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    role VARCHAR(20) NOT NULL CHECK (role IN ('COACH', 'COACHEE')),
    status VARCHAR(20) NOT NULL CHECK (status IN ('NAME_REQUIRED', 'PENDING', 'ACTIVE')),
    real_name VARCHAR(20),
    provider VARCHAR(20) NOT NULL CHECK (provider IN ('KAKAO', 'GOOGLE', 'APPLE')),
    provider_user_id VARCHAR(255) NOT NULL,
    approved_at TIMESTAMPTZ,
    apple_refresh_token TEXT,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ
);

CREATE UNIQUE INDEX uq_users_provider_provider_user_id
    ON users (provider, provider_user_id) WHERE deleted_at IS NULL;

CREATE TABLE plans (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    goal VARCHAR(100) NOT NULL,
    duration_weeks SMALLINT NOT NULL,
    status VARCHAR(20) NOT NULL
        CHECK (status IN ('PENDING', 'REJECTED', 'APPROVED', 'STOPPED', 'REVIEWED', 'COMPLETED')),
    approved_at TIMESTAMPTZ,
    start_date DATE,
    end_date DATE,
    stopped_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ
);

CREATE TABLE plan_tasks (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    plan_id BIGINT NOT NULL REFERENCES plans (id) ON DELETE CASCADE,
    position SMALLINT NOT NULL,
    title VARCHAR(30) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ
);

CREATE UNIQUE INDEX uq_plan_tasks_plan_id_position
    ON plan_tasks (plan_id, position) WHERE deleted_at IS NULL;

CREATE TABLE plan_rejections (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    plan_id BIGINT NOT NULL REFERENCES plans (id) ON DELETE CASCADE,
    reason VARCHAR(300) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ
);

CREATE TABLE daily_records (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    plan_id BIGINT NOT NULL REFERENCES plans (id) ON DELETE CASCADE,
    record_date DATE NOT NULL,
    comment VARCHAR(300),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ
);

CREATE UNIQUE INDEX uq_daily_records_plan_id_record_date
    ON daily_records (plan_id, record_date) WHERE deleted_at IS NULL;

CREATE TABLE task_scores (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    daily_record_id BIGINT NOT NULL REFERENCES daily_records (id) ON DELETE CASCADE,
    plan_task_id BIGINT NOT NULL REFERENCES plan_tasks (id) ON DELETE CASCADE,
    score SMALLINT NOT NULL CHECK (score BETWEEN 0 AND 10),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ
);

CREATE UNIQUE INDEX uq_task_scores_daily_record_id_plan_task_id
    ON task_scores (daily_record_id, plan_task_id) WHERE deleted_at IS NULL;

CREATE TABLE reviews (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    plan_id BIGINT NOT NULL REFERENCES plans (id) ON DELETE CASCADE,
    content VARCHAR(2000) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ
);

CREATE UNIQUE INDEX uq_reviews_plan_id
    ON reviews (plan_id) WHERE deleted_at IS NULL;

CREATE TABLE cheers (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    review_id BIGINT NOT NULL REFERENCES reviews (id) ON DELETE CASCADE,
    content VARCHAR(2000) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ
);

CREATE UNIQUE INDEX uq_cheers_review_id
    ON cheers (review_id) WHERE deleted_at IS NULL;

CREATE TABLE device_tokens (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    expo_push_token VARCHAR(255) NOT NULL UNIQUE,
    platform VARCHAR(20) NOT NULL CHECK (platform IN ('IOS', 'ANDROID')),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE refresh_tokens (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash CHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);
