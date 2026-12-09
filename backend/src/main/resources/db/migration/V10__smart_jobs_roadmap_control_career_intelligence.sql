-- CareerPilot AI — Sprint 6 schema additions. V1-V9 are immutable; this migration is purely additive
-- (ADD COLUMN with defaults / new tables) — no existing row is rewritten, deleted or re-keyed.

-- =========================================================================
-- 1) Smart Job Import: extra job_posting attributes
-- =========================================================================
ALTER TABLE job_posting
    ADD COLUMN employment_type          VARCHAR(30),
    ADD COLUMN experience_requirements  TEXT,
    -- JSON array of technology/skill names extracted from the posting (preview/context only).
    ADD COLUMN technical_requirements   TEXT,
    ADD COLUMN source                   VARCHAR(100),
    -- Where the record came from: MANUAL | SMART_IMPORT | BULK_IMPORT | DISCOVERY (never an application).
    ADD COLUMN import_origin            VARCHAR(20) NOT NULL DEFAULT 'MANUAL'
        CHECK (import_origin IN ('MANUAL', 'SMART_IMPORT', 'BULK_IMPORT', 'DISCOVERY')),
    -- Provider-side id for discovered postings (duplicate detection across searches).
    ADD COLUMN external_id              VARCHAR(200);
CREATE INDEX idx_job_posting_owner_external ON job_posting (owner_id, external_id) WHERE external_id IS NOT NULL;

-- =========================================================================
-- 2) Roadmap: full user control, history, editable topics/tasks
-- =========================================================================
ALTER TABLE roadmap
    ADD COLUMN title               VARCHAR(200),
    ADD COLUMN origin              VARCHAR(10) NOT NULL DEFAULT 'AI' CHECK (origin IN ('AI', 'MANUAL')),
    ADD COLUMN lifecycle           VARCHAR(12) NOT NULL DEFAULT 'ACTIVE' CHECK (lifecycle IN ('ACTIVE', 'COMPLETED', 'ARCHIVED')),
    ADD COLUMN weekly_study_hours  INTEGER CHECK (weekly_study_hours IS NULL OR weekly_study_hours BETWEEN 1 AND 100),
    ADD COLUMN start_date          DATE,
    ADD COLUMN personal_objectives TEXT;
UPDATE roadmap SET title = 'Career roadmap: ' || target_role WHERE title IS NULL;
ALTER TABLE roadmap ALTER COLUMN title SET NOT NULL;
CREATE INDEX idx_roadmap_lifecycle ON roadmap (user_profile_id, lifecycle);

-- Skills the user chose to develop (and the level they want). skill_id is nullable: a roadmap may name a
-- skill that is not (yet) in the inventory; deleting an inventory skill must not delete the plan.
CREATE TABLE roadmap_skill_target (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    roadmap_id     BIGINT NOT NULL REFERENCES roadmap (id) ON DELETE CASCADE,
    skill_id       BIGINT REFERENCES skill (id) ON DELETE SET NULL,
    skill_name     VARCHAR(100) NOT NULL,
    desired_level  SMALLINT CHECK (desired_level IS NULL OR desired_level BETWEEN 1 AND 5),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_roadmap_skill_target_roadmap ON roadmap_skill_target (roadmap_id);
CREATE UNIQUE INDEX uq_roadmap_skill_target_name ON roadmap_skill_target (roadmap_id, lower(skill_name));

CREATE TABLE roadmap_topic (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    roadmap_id   BIGINT NOT NULL REFERENCES roadmap (id) ON DELETE CASCADE,
    month_index  INTEGER NOT NULL CHECK (month_index >= 1),
    title        VARCHAR(200) NOT NULL,
    description  TEXT,
    priority     VARCHAR(10) NOT NULL DEFAULT 'MEDIUM' CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH')),
    origin       VARCHAR(10) NOT NULL DEFAULT 'MANUAL' CHECK (origin IN ('AI', 'MANUAL')),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_roadmap_topic_roadmap ON roadmap_topic (roadmap_id);

ALTER TABLE roadmap_task
    ADD COLUMN topic_id       BIGINT REFERENCES roadmap_topic (id) ON DELETE SET NULL,
    ADD COLUMN week_index     INTEGER CHECK (week_index IS NULL OR week_index >= 1),
    ADD COLUMN priority       VARCHAR(10) NOT NULL DEFAULT 'MEDIUM' CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH')),
    ADD COLUMN notes          TEXT,
    ADD COLUMN origin         VARCHAR(10) NOT NULL DEFAULT 'AI' CHECK (origin IN ('AI', 'MANUAL')),
    -- TRUE once the user edited/moved the task: AI regeneration must never overwrite it.
    ADD COLUMN user_modified  BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN completed_at   TIMESTAMPTZ;
ALTER TABLE roadmap_task ALTER COLUMN topic TYPE VARCHAR(300);
CREATE INDEX idx_roadmap_task_topic ON roadmap_task (topic_id);

-- =========================================================================
-- 3) Rejection feedback on applications (stated by the company, optional)
-- =========================================================================
ALTER TABLE application
    ADD COLUMN rejection_reason  VARCHAR(30) CHECK (rejection_reason IS NULL OR rejection_reason IN (
        'INSUFFICIENT_EXPERIENCE', 'TECHNICAL_SKILL_GAP', 'LANGUAGE_REQUIREMENT', 'SALARY_MISMATCH',
        'LOCATION_OR_WORK_MODEL', 'EDUCATION_REQUIREMENT', 'POSITION_CLOSED', 'OTHER', 'UNKNOWN')),
    ADD COLUMN company_feedback  TEXT;

-- =========================================================================
-- 4) Personalized career reports (saved, dated, generated only on request)
-- =========================================================================
CREATE TABLE career_report (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_id        BIGINT NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    generated_at    TIMESTAMPTZ NOT NULL,
    model_used      VARCHAR(100) NOT NULL,
    prompt_version  VARCHAR(20) NOT NULL,
    -- sha256(owner|model|prompt|data snapshot): identical inputs are served from the saved report, no AI call.
    cache_key       VARCHAR(128) NOT NULL,
    input_tokens    INTEGER,
    output_tokens   INTEGER,
    -- Validated AI sections (JSON) and the deterministic data snapshot the report was based on (JSON).
    content         TEXT NOT NULL,
    data_snapshot   TEXT NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_career_report_owner ON career_report (owner_id, generated_at DESC);
CREATE INDEX idx_career_report_cache ON career_report (owner_id, cache_key);
