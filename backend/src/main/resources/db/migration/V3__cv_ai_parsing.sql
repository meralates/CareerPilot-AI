-- CareerPilot AI — Sprint 3A schema additions (AI infrastructure & CV parsing).
-- V1/V2 are immutable; this migration only adds new tables.

-- =========================================================================
-- profile module: Languages (new CV category, distinct from Skill — proficiency
-- is a stated language level, not a 0..5 learning-progress scale).
-- =========================================================================

CREATE TABLE language (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_profile_id BIGINT NOT NULL REFERENCES user_profile (id) ON DELETE CASCADE,
    name            VARCHAR(100) NOT NULL,
    proficiency     VARCHAR(20) NOT NULL
        CHECK (proficiency IN ('BASIC', 'CONVERSATIONAL', 'PROFESSIONAL', 'FLUENT', 'NATIVE')),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_language_profile_name UNIQUE (user_profile_id, name)
);

-- =========================================================================
-- profile module: AI CV parsing results (staging area for AI-suggested data —
-- never written directly into Education/WorkExperience/etc.; only the "apply"
-- endpoint, driven by explicit user approval, creates those rows).
-- =========================================================================

CREATE TABLE resume_parse_result (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    resume_id       BIGINT NOT NULL REFERENCES resume (id) ON DELETE CASCADE,
    model_used      VARCHAR(100) NOT NULL,
    prompt_version  VARCHAR(20) NOT NULL,
    status          VARCHAR(20) NOT NULL CHECK (status IN ('SUCCESS', 'FAILED')),
    extracted_data  TEXT,
    error_message   TEXT,
    input_tokens    INTEGER,
    output_tokens   INTEGER,
    cache_key       VARCHAR(128) NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_resume_parse_result_resume_id ON resume_parse_result (resume_id);

-- Only SUCCESS results dedupe/cache. A FAILED attempt must never block retrying with the
-- same resume/model/prompt — a plain table-level UNIQUE constraint on cache_key would do that,
-- so a partial index is used instead.
CREATE UNIQUE INDEX uq_resume_parse_result_cache_key ON resume_parse_result (cache_key) WHERE status = 'SUCCESS';
