-- CareerPilot AI — Sprint 3C schema additions (AI CV Optimizer / FR-09, Interview Preparation / FR-10).
-- V1-V4 are immutable; this migration only adds columns/constraints to the existing, still-empty
-- preparation table (no service ever wrote to it before this sprint).

-- content was NOT NULL in V1 — a FAILED AI call (bad JSON, provider error, timeout) has no
-- structured content to store, mirroring job_analysis/resume_parse_result's FAILED rows.
ALTER TABLE preparation ALTER COLUMN content DROP NOT NULL;

ALTER TABLE preparation
    ADD COLUMN model_used VARCHAR(100) NOT NULL DEFAULT 'unconfigured',
    ADD COLUMN prompt_version VARCHAR(20) NOT NULL DEFAULT 'v1',
    ADD COLUMN cache_key VARCHAR(128) NOT NULL DEFAULT '',
    ADD COLUMN profile_version_hash VARCHAR(64),
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'SUCCESS' CHECK (status IN ('SUCCESS', 'FAILED')),
    ADD COLUMN outdated BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN error_message TEXT,
    ADD COLUMN input_tokens INTEGER,
    ADD COLUMN output_tokens INTEGER;

ALTER TABLE preparation ALTER COLUMN model_used DROP DEFAULT;
ALTER TABLE preparation ALTER COLUMN prompt_version DROP DEFAULT;
ALTER TABLE preparation ALTER COLUMN cache_key DROP DEFAULT;
ALTER TABLE preparation ALTER COLUMN status DROP DEFAULT;

-- Only SUCCESS rows dedupe/cache — a FAILED attempt must never block retrying with the same
-- job posting/resume/profile/model/prompt combination (same rationale as V3/V4's cache_key
-- partial unique index; see CHALLENGES.md #19 for the full-UNIQUE mistake this avoids).
CREATE UNIQUE INDEX uq_preparation_cache_key ON preparation (cache_key) WHERE status = 'SUCCESS';

-- "Latest result for this job posting + type (+ resume, for CV_SUGGESTION)" is the main read path.
CREATE INDEX idx_preparation_job_posting_type ON preparation (job_posting_id, type);
