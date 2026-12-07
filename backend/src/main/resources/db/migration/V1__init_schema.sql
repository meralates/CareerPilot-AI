-- CareerPilot AI — initial schema
-- Reflects docs/DATABASE.md ERD. Enum-like columns are VARCHAR + CHECK constraint
-- (not native Postgres ENUM) so allowed values can evolve with a plain migration.

-- =========================================================================
-- profile module
-- =========================================================================

CREATE TABLE user_profile (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    full_name       VARCHAR(150) NOT NULL,
    target_position VARCHAR(150),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE resume (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_profile_id   BIGINT NOT NULL REFERENCES user_profile (id) ON DELETE CASCADE,
    type              VARCHAR(20) NOT NULL CHECK (type IN ('MASTER', 'APPLICATION')),
    source_file_name  VARCHAR(255),
    extracted_text    TEXT,
    version           INTEGER NOT NULL DEFAULT 1,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_resume_user_profile ON resume (user_profile_id);

CREATE TABLE skill (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_profile_id  BIGINT NOT NULL REFERENCES user_profile (id) ON DELETE CASCADE,
    name             VARCHAR(100) NOT NULL,
    current_level    SMALLINT NOT NULL CHECK (current_level BETWEEN 0 AND 5),
    target_level     SMALLINT NOT NULL CHECK (target_level BETWEEN 0 AND 5),
    learning_status  VARCHAR(20) NOT NULL CHECK (learning_status IN ('NOT_STARTED', 'IN_PROGRESS', 'COMPLETED')),
    notes            TEXT,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_skill_profile_name UNIQUE (user_profile_id, name)
);
CREATE INDEX idx_skill_user_profile ON skill (user_profile_id);

CREATE TABLE skill_resource (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    skill_id    BIGINT NOT NULL REFERENCES skill (id) ON DELETE CASCADE,
    title       VARCHAR(200) NOT NULL,
    url         VARCHAR(500),
    notes       TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_skill_resource_skill ON skill_resource (skill_id);

CREATE TABLE project (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_profile_id     BIGINT NOT NULL REFERENCES user_profile (id) ON DELETE CASCADE,
    name                VARCHAR(150) NOT NULL,
    description         TEXT,
    status              VARCHAR(20) NOT NULL CHECK (status IN ('PLANNED', 'IN_PROGRESS', 'COMPLETED')),
    tech_stack          VARCHAR(500),
    architecture_notes  TEXT,
    challenges          TEXT,
    evidence_url        VARCHAR(500),
    demo_url            VARCHAR(500),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_project_user_profile ON project (user_profile_id);

CREATE TABLE project_skill (
    project_id  BIGINT NOT NULL REFERENCES project (id) ON DELETE CASCADE,
    skill_id    BIGINT NOT NULL REFERENCES skill (id) ON DELETE CASCADE,
    PRIMARY KEY (project_id, skill_id)
);

-- =========================================================================
-- network module
-- =========================================================================

CREATE TABLE category (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_category_name UNIQUE (name)
);

CREATE TABLE contact (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    full_name        VARCHAR(150) NOT NULL,
    company          VARCHAR(150),
    title            VARCHAR(150),
    university       VARCHAR(150),
    graduation_year  INTEGER,
    linkedin_url     VARCHAR(500),
    email            VARCHAR(200),
    phone            VARCHAR(50),
    contact_status   VARCHAR(20) NOT NULL
        CHECK (contact_status IN ('NOT_CONTACTED', 'CONTACTED', 'IN_CONVERSATION', 'INACTIVE')),
    referral_status  VARCHAR(20) NOT NULL
        CHECK (referral_status IN ('NOT_REQUESTED', 'REQUESTED', 'PROVIDED', 'DECLINED')),
    notes            TEXT,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_contact_company ON contact (company);

CREATE TABLE contact_category (
    contact_id   BIGINT NOT NULL REFERENCES contact (id) ON DELETE CASCADE,
    category_id  BIGINT NOT NULL REFERENCES category (id) ON DELETE CASCADE,
    PRIMARY KEY (contact_id, category_id)
);

CREATE TABLE interaction (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    contact_id        BIGINT NOT NULL REFERENCES contact (id) ON DELETE CASCADE,
    interaction_date  DATE NOT NULL,
    follow_up_date    DATE,
    notes             TEXT,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_interaction_contact ON interaction (contact_id);
CREATE INDEX idx_interaction_follow_up_date ON interaction (follow_up_date);

-- Belirli bir başvuruya FK yoktur: hangi başvuruda bu kişi referans oldu bilgisi
-- application.referral_contact_id üzerinden okunur (job <-> network döngüsel bağımlılığı önlenir).
CREATE TABLE referral (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    contact_id     BIGINT NOT NULL REFERENCES contact (id) ON DELETE CASCADE,
    status         VARCHAR(20) NOT NULL
        CHECK (status IN ('NOT_REQUESTED', 'REQUESTED', 'PROVIDED', 'DECLINED')),
    referral_date  DATE,
    notes          TEXT,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_referral_contact ON referral (contact_id);

-- =========================================================================
-- job module
-- =========================================================================

CREATE TABLE job_posting (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    company     VARCHAR(150) NOT NULL,
    position    VARCHAR(150) NOT NULL,
    seniority   VARCHAR(50),
    location    VARCHAR(150),
    work_mode   VARCHAR(30),
    url         VARCHAR(500),
    full_text   TEXT NOT NULL,
    salary      NUMERIC(12, 2),
    deadline    DATE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_job_posting_deadline ON job_posting (deadline);

-- resume_id ve referral_contact_id nullable: status = SAVED iken henüz seçilmemiş olabilir.
-- Her iki FK de nullable olduğu için silme davranışı SET NULL: CV veya kişi silinirse
-- başvuru kaydı (ve durum geçmişi) kaybolmaz, sadece referansı boşalır.
CREATE TABLE application (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    job_posting_id       BIGINT NOT NULL REFERENCES job_posting (id) ON DELETE CASCADE,
    resume_id            BIGINT REFERENCES resume (id) ON DELETE SET NULL,
    referral_contact_id  BIGINT REFERENCES contact (id) ON DELETE SET NULL,
    source               VARCHAR(20) NOT NULL
        CHECK (source IN ('LINKEDIN', 'CAREER_SITE', 'NETWORK', 'DIRECT_CV', 'OTHER')),
    applied_date         DATE,
    status               VARCHAR(20) NOT NULL
        CHECK (status IN ('SAVED', 'APPLIED', 'ASSESSMENT', 'INTERVIEW', 'OFFER', 'REJECTED', 'WITHDRAWN')),
    notes                TEXT,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_application_job_posting ON application (job_posting_id);
CREATE INDEX idx_application_resume ON application (resume_id);
CREATE INDEX idx_application_referral_contact ON application (referral_contact_id);
-- Application Insights, status <> 'SAVED' filtresiyle sorgular; bu index o filtreyi hızlandırır.
CREATE INDEX idx_application_status ON application (status);

CREATE TABLE status_event (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    application_id  BIGINT NOT NULL REFERENCES application (id) ON DELETE CASCADE,
    status          VARCHAR(20) NOT NULL
        CHECK (status IN ('SAVED', 'APPLIED', 'ASSESSMENT', 'INTERVIEW', 'OFFER', 'REJECTED', 'WITHDRAWN')),
    event_at        TIMESTAMPTZ NOT NULL,
    notes           TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_status_event_application ON status_event (application_id);
-- "İlk geri dönüş / mülakat tarihi" bu index ile (application_id, event_at) sıralı okunur.
CREATE INDEX idx_status_event_application_event_at ON status_event (application_id, event_at);

-- =========================================================================
-- analysis module
-- =========================================================================

-- resume_id NOT NULL ve CASCADE: analiz, belirli bir CV anlık görüntüsüne bağlıdır;
-- o CV sürümü silinirse analiz de anlamını kaybeder.
CREATE TABLE job_analysis (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    job_posting_id       BIGINT NOT NULL REFERENCES job_posting (id) ON DELETE CASCADE,
    resume_id            BIGINT NOT NULL REFERENCES resume (id) ON DELETE CASCADE,
    profile_version_hash VARCHAR(64) NOT NULL,
    model_used           VARCHAR(100) NOT NULL,
    prompt_version       VARCHAR(20) NOT NULL,
    technical_score      NUMERIC(5, 2),
    coverage_ratio       NUMERIC(5, 2),
    cache_key            VARCHAR(128) NOT NULL,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_job_analysis_cache_key UNIQUE (cache_key)
);
CREATE INDEX idx_job_analysis_job_posting ON job_analysis (job_posting_id);
CREATE INDEX idx_job_analysis_resume ON job_analysis (resume_id);

CREATE TABLE requirement (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    job_analysis_id   BIGINT NOT NULL REFERENCES job_analysis (id) ON DELETE CASCADE,
    category          VARCHAR(20) NOT NULL CHECK (category IN ('SKILL', 'EXPERIENCE', 'EDUCATION', 'LANGUAGE')),
    requirement_text  TEXT NOT NULL,
    importance        VARCHAR(20) NOT NULL CHECK (importance IN ('MANDATORY', 'PREFERRED', 'UNSPECIFIED')),
    match_status      VARCHAR(20) NOT NULL CHECK (match_status IN ('MET', 'PARTIAL', 'MISSING', 'UNVERIFIED')),
    -- İlan metninden kaynak kanıt ile kullanıcı kanıtı kasıtlı olarak ayrı sütunlardadır.
    source_evidence   TEXT,
    user_evidence     TEXT,
    weight            NUMERIC(4, 2) NOT NULL,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_requirement_job_analysis ON requirement (job_analysis_id);

-- job_analysis_id ve resume_id nullable + SET NULL: hazırlık, analiz veya CV sürümü silinse de kaybolmaz.
CREATE TABLE preparation (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    job_posting_id   BIGINT NOT NULL REFERENCES job_posting (id) ON DELETE CASCADE,
    job_analysis_id  BIGINT REFERENCES job_analysis (id) ON DELETE SET NULL,
    resume_id        BIGINT REFERENCES resume (id) ON DELETE SET NULL,
    type             VARCHAR(20) NOT NULL CHECK (type IN ('CV_SUGGESTION', 'INTERVIEW_GUIDE', 'COVER_LETTER')),
    content          TEXT NOT NULL,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_preparation_job_posting ON preparation (job_posting_id);
CREATE INDEX idx_preparation_job_analysis ON preparation (job_analysis_id);
CREATE INDEX idx_preparation_resume ON preparation (resume_id);

-- =========================================================================
-- calendar module (yalnızca manuel etkinlikler — otomatik yansıma query-time)
-- =========================================================================

CREATE TABLE calendar_event (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    title       VARCHAR(200) NOT NULL,
    event_date  DATE NOT NULL,
    notes       TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_calendar_event_date ON calendar_event (event_date);

-- =========================================================================
-- roadmap module
-- =========================================================================

CREATE TABLE roadmap (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_profile_id  BIGINT NOT NULL REFERENCES user_profile (id) ON DELETE CASCADE,
    target_role      VARCHAR(150) NOT NULL,
    horizon_months   INTEGER NOT NULL,
    generated_at     TIMESTAMPTZ NOT NULL,
    model_used       VARCHAR(100) NOT NULL,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_roadmap_user_profile ON roadmap (user_profile_id);

CREATE TABLE roadmap_task (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    roadmap_id         BIGINT NOT NULL REFERENCES roadmap (id) ON DELETE CASCADE,
    month_index        INTEGER NOT NULL,
    topic              VARCHAR(200) NOT NULL,
    status             VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'DONE')),
    linked_skill_id    BIGINT REFERENCES skill (id) ON DELETE SET NULL,
    linked_project_id  BIGINT REFERENCES project (id) ON DELETE SET NULL,
    -- Career Calendar "öğrenme hedefleri" olarak bu tarihi otomatik gösterir (varsa).
    due_date           DATE,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_roadmap_task_roadmap ON roadmap_task (roadmap_id);
CREATE INDEX idx_roadmap_task_due_date ON roadmap_task (due_date);
