-- CareerPilot AI — Sprint 2 schema additions.
-- V1 is immutable; this migration only adds new tables/columns/seed data.

-- =========================================================================
-- profile module: structured CV sections (eğitim, iş deneyimi, sertifika)
-- =========================================================================

CREATE TABLE education (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_profile_id BIGINT NOT NULL REFERENCES user_profile (id) ON DELETE CASCADE,
    institution     VARCHAR(200) NOT NULL,
    degree          VARCHAR(150),
    field_of_study  VARCHAR(150),
    start_date      DATE,
    end_date        DATE,
    description     TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_education_user_profile ON education (user_profile_id);

CREATE TABLE work_experience (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_profile_id BIGINT NOT NULL REFERENCES user_profile (id) ON DELETE CASCADE,
    company         VARCHAR(200) NOT NULL,
    title           VARCHAR(150) NOT NULL,
    employment_type VARCHAR(20) NOT NULL
        CHECK (employment_type IN ('FULL_TIME', 'PART_TIME', 'INTERNSHIP', 'FREELANCE', 'CONTRACT')),
    start_date      DATE,
    end_date        DATE,
    is_current      BOOLEAN NOT NULL DEFAULT false,
    description     TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_work_experience_user_profile ON work_experience (user_profile_id);

CREATE TABLE certificate (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_profile_id      BIGINT NOT NULL REFERENCES user_profile (id) ON DELETE CASCADE,
    name                 VARCHAR(200) NOT NULL,
    issuing_organization VARCHAR(200),
    issue_date           DATE,
    expiry_date          DATE,
    credential_url       VARCHAR(500),
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_certificate_user_profile ON certificate (user_profile_id);

-- =========================================================================
-- skill: öğrenme hedefi ve hedef tarihi
-- =========================================================================

ALTER TABLE skill ADD COLUMN learning_goal TEXT;
ALTER TABLE skill ADD COLUMN target_date DATE;
-- Serbest metin kategori (ör. "Programming Language", "Framework", "Soft Skill") — dokümanda
-- sabit bir kategori listesi verilmediği için kullanıcı kendi kategorisini girer.
ALTER TABLE skill ADD COLUMN category VARCHAR(100);
CREATE INDEX idx_skill_category ON skill (category);

-- =========================================================================
-- project: bireysel sorumluluklar (mimari notlarından ayrı bir alan)
-- =========================================================================

ALTER TABLE project ADD COLUMN responsibilities TEXT;

-- =========================================================================
-- resume: kalıcı dosya depolama meta verisi
-- storage_key: diskteki/volume'daki fiziksel dosya adı (UUID tabanlı, source_file_name'den
-- bağımsız — kullanıcıya gösterilen orijinal ad ile depolama anahtarı kasıtlı olarak ayrılır).
-- =========================================================================

ALTER TABLE resume ADD COLUMN storage_key VARCHAR(255);
ALTER TABLE resume ADD COLUMN content_type VARCHAR(100);
ALTER TABLE resume ADD COLUMN file_size_bytes BIGINT;

-- =========================================================================
-- job: çalışma modeli sabit seçeneklere kısıtlanır (Remote / Hybrid / On-site)
-- =========================================================================

ALTER TABLE job_posting ADD CONSTRAINT chk_job_posting_work_mode
    CHECK (work_mode IN ('REMOTE', 'HYBRID', 'ON_SITE') OR work_mode IS NULL);

-- =========================================================================
-- network: varsayılan kategoriler (idempotent seed)
-- =========================================================================

INSERT INTO category (name) VALUES
    ('University Alumni'),
    ('Former Colleagues & Internship Contacts'),
    ('Personal Connections'),
    ('Industry Professionals & Recruiters'),
    ('Education & Events')
ON CONFLICT (name) DO NOTHING;
