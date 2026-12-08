-- CareerPilot AI — Sprint 3D schema additions (AI Career Roadmap / FR-07).
-- V1-V5 are immutable; this migration only adds columns/constraints to the existing, still-empty
-- roadmap table (no service ever wrote to it before this sprint). roadmap_task needs no schema
-- change at all — its existing columns (topic/status/linked_skill_id/linked_project_id/due_date)
-- already cover "practical learning tasks" the user can mark done.

ALTER TABLE roadmap
    ADD COLUMN prompt_version VARCHAR(20) NOT NULL DEFAULT 'v1',
    ADD COLUMN cache_key VARCHAR(128) NOT NULL DEFAULT '',
    ADD COLUMN profile_version_hash VARCHAR(64),
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'SUCCESS' CHECK (status IN ('SUCCESS', 'FAILED')),
    ADD COLUMN outdated BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN error_message TEXT,
    ADD COLUMN input_tokens INTEGER,
    ADD COLUMN output_tokens INTEGER,
    -- Doğrulanmış, ay bazlı betimsel içerik (objective/prioritySkills/technicalSubtopics/
    -- suggestedPortfolioProjects/completionCriteria/skillGapRationale) JSON olarak burada tutulur
    -- — "practical tasks" ayrı, sahici roadmap_task satırlarıdır (tamamlanma durumu tutulabilsin
    -- diye). Bkz. resume_parse_result.extracted_data ile aynı desen.
    ADD COLUMN content TEXT,
    -- Roadmap üretilirken kullanıcının (varsa) dahil ettiği Bulk Job Analysis ilan kimlikleri,
    -- virgülle ayrılmış metin olarak — hem görüntüleme hem outdated kontrolü için (bkz.
    -- RoadmapService: bu kimlik kümesiyle Bulk Job Analysis yeniden hesaplanıp cache key'e dahil
    -- edilir). Roadmap, toplu analiz olmadan da üretilebildiği için nullable.
    ADD COLUMN source_job_posting_ids TEXT;

ALTER TABLE roadmap ALTER COLUMN prompt_version DROP DEFAULT;
ALTER TABLE roadmap ALTER COLUMN cache_key DROP DEFAULT;
ALTER TABLE roadmap ALTER COLUMN status DROP DEFAULT;

-- Only SUCCESS rows dedupe/cache — a FAILED attempt must never block retrying with the same
-- target role/profile/model/prompt/bulk-analysis-selection combination (same rationale as
-- V3/V4/V5's cache_key partial unique index).
CREATE UNIQUE INDEX uq_roadmap_cache_key ON roadmap (cache_key) WHERE status = 'SUCCESS';
