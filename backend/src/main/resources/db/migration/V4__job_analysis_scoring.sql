-- CareerPilot AI — Sprint 3B schema additions (AI Job Compatibility Analysis).
-- V1/V2/V3 are immutable; this migration only adds columns/constraints to the existing
-- job_analysis/requirement tables (empty so far — Sprint 3A never populated them).

-- =========================================================================
-- job_analysis: status/outdated tracking + per-category eligibility, mirroring the
-- resume_parse_result cache pattern (V3) instead of repeating the Sprint 3A bug where a
-- full UNIQUE constraint on cache_key blocked retrying a FAILED attempt and forced an
-- insert-before-delete flush ordering conflict on force re-analysis (see CHALLENGES.md #19).
-- =========================================================================

ALTER TABLE job_analysis DROP CONSTRAINT uq_job_analysis_cache_key;

ALTER TABLE job_analysis
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'SUCCESS' CHECK (status IN ('SUCCESS', 'FAILED')),
    ADD COLUMN outdated BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN error_message TEXT,
    ADD COLUMN input_tokens INTEGER,
    ADD COLUMN output_tokens INTEGER,
    ADD COLUMN experience_eligibility VARCHAR(20)
        CHECK (experience_eligibility IN ('MET', 'PARTIAL', 'MISSING', 'UNVERIFIED')),
    ADD COLUMN education_eligibility VARCHAR(20)
        CHECK (education_eligibility IN ('MET', 'PARTIAL', 'MISSING', 'UNVERIFIED')),
    ADD COLUMN language_eligibility VARCHAR(20)
        CHECK (language_eligibility IN ('MET', 'PARTIAL', 'MISSING', 'UNVERIFIED'));

ALTER TABLE job_analysis ALTER COLUMN status DROP DEFAULT;

-- Only SUCCESS rows dedupe/cache — a FAILED attempt must never block retrying with the same
-- job posting/profile/model/prompt combination (same rationale as V3's resume_parse_result).
CREATE UNIQUE INDEX uq_job_analysis_cache_key ON job_analysis (cache_key) WHERE status = 'SUCCESS';

-- =========================================================================
-- requirement: separate requirement name from its description, optional explicit
-- minimum experience/level (free text — never inferred/guessed, only recorded when the
-- job posting states it explicitly), and two new categories (Certifications, Soft Skills)
-- per FR-04's requirement taxonomy.
-- =========================================================================

ALTER TABLE requirement DROP CONSTRAINT requirement_category_check;
ALTER TABLE requirement ADD CONSTRAINT requirement_category_check
    CHECK (category IN ('SKILL', 'EXPERIENCE', 'EDUCATION', 'LANGUAGE', 'CERTIFICATION', 'SOFT_SKILL'));

ALTER TABLE requirement
    ADD COLUMN name VARCHAR(200) NOT NULL DEFAULT '',
    ADD COLUMN minimum_level VARCHAR(200);

ALTER TABLE requirement ALTER COLUMN name DROP DEFAULT;
