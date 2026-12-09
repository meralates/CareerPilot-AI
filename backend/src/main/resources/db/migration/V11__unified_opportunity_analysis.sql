-- Sprint 7: Unified AI Career Assistant. Yalnızca EKLEME (V1-V10 değişmez).
-- 1) Analiz edilmiş ama kullanıcı tarafından henüz kaydedilmemiş ilanlar: job_posting.draft = TRUE
--    (Job Management listesi, takvim ve son-tarih görünümlerinden gizlenir; başvuru DEĞİLDİR).
-- 2) content_hash: aynı ilan metninin tekrar analizinde mevcut kaydı (ve önbelleği) bulmak için.
ALTER TABLE job_posting
    ADD COLUMN draft        BOOLEAN     NOT NULL DEFAULT FALSE,
    ADD COLUMN content_hash VARCHAR(64);

ALTER TABLE job_posting DROP CONSTRAINT IF EXISTS job_posting_import_origin_check;
ALTER TABLE job_posting
    ADD CONSTRAINT job_posting_import_origin_check
        CHECK (import_origin IN ('MANUAL', 'SMART_IMPORT', 'BULK_IMPORT', 'DISCOVERY', 'OPPORTUNITY'));

CREATE INDEX idx_job_posting_owner_content_hash ON job_posting (owner_id, content_hash);

-- Birleşik analizin AI'nin ürettiği kısmı (CV stratejisi, proje önerileri, aksiyonlar). Gereksinimler/puan
-- mevcut job_analysis + requirement tablolarında kalır; ağ eşleşmeleri her okumada deterministik hesaplanır.
CREATE TABLE opportunity_analysis (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_id             BIGINT       NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    job_posting_id       BIGINT       NOT NULL REFERENCES job_posting (id) ON DELETE CASCADE,
    job_analysis_id      BIGINT       NOT NULL REFERENCES job_analysis (id) ON DELETE CASCADE,
    profile_version_hash VARCHAR(64)  NOT NULL,
    strategy_json        TEXT         NOT NULL,
    model_used           VARCHAR(100) NOT NULL,
    prompt_version       VARCHAR(20)  NOT NULL,
    input_tokens         INTEGER,
    output_tokens        INTEGER,
    latency_ms           BIGINT,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_opportunity_analysis_job UNIQUE (job_posting_id)
);
CREATE INDEX idx_opportunity_analysis_owner ON opportunity_analysis (owner_id, created_at DESC);
