-- Sprint 5 / ADR-0006: çok kullanıcılı sahiplik. Yalnızca EKLEME + geriye dönük doldurma; hiçbir satır
-- silinmez/yeniden oluşturulmaz, hiçbir id değişmez.

CREATE TABLE app_user (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email         VARCHAR(254) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    first_name    VARCHAR(100) NOT NULL,
    last_name     VARCHAR(100) NOT NULL DEFAULT '',
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);
-- E-posta uygulama tarafında küçük harfe normalize edilir; indeks büyük/küçük harf tekrarını da engeller.
CREATE UNIQUE INDEX uq_app_user_email ON app_user (lower(email));

-- Legacy hesap: mevcut veri varsa sahibi olur. Parola "!" (giriş yapılamaz) olarak açılır; uygulama
-- açılışında LegacyUserBootstrap eski APP_AUTH_PASSWORD_HASH özetini TEK SEFERLİK buraya aktarır.
DO $$
DECLARE
    legacy_email TEXT := '${legacy_email}';
    owner_name   TEXT;
    has_data     BOOLEAN;
BEGIN
    SELECT EXISTS (SELECT 1 FROM user_profile) OR EXISTS (SELECT 1 FROM job_posting)
        OR EXISTS (SELECT 1 FROM contact) OR EXISTS (SELECT 1 FROM category)
        OR EXISTS (SELECT 1 FROM calendar_event) INTO has_data;
    IF has_data THEN
        IF legacy_email = '' THEN
            RAISE EXCEPTION 'APP_LEGACY_EMAIL must be set: existing data needs an owner account (ADR-0006)';
        END IF;
        SELECT COALESCE(NULLIF(trim(up.full_name), ''), 'User') INTO owner_name FROM user_profile up ORDER BY up.id LIMIT 1;
        owner_name := COALESCE(owner_name, 'User');
        INSERT INTO app_user (email, password_hash, first_name, last_name)
        VALUES (lower(legacy_email), '!', split_part(owner_name, ' ', 1),
                trim(substr(owner_name, length(split_part(owner_name, ' ', 1)) + 1)));
    END IF;
END $$;

-- user_profile.user_id (1:1)
ALTER TABLE user_profile ADD COLUMN user_id BIGINT REFERENCES app_user (id) ON DELETE CASCADE;
UPDATE user_profile SET user_id = (SELECT id FROM app_user ORDER BY id LIMIT 1);
ALTER TABLE user_profile ALTER COLUMN user_id SET NOT NULL;
CREATE UNIQUE INDEX uq_user_profile_user ON user_profile (user_id);

-- Kök kayıtlar: owner_id
ALTER TABLE job_posting    ADD COLUMN owner_id BIGINT REFERENCES app_user (id) ON DELETE CASCADE;
ALTER TABLE contact        ADD COLUMN owner_id BIGINT REFERENCES app_user (id) ON DELETE CASCADE;
ALTER TABLE category       ADD COLUMN owner_id BIGINT REFERENCES app_user (id) ON DELETE CASCADE;
ALTER TABLE calendar_event ADD COLUMN owner_id BIGINT REFERENCES app_user (id) ON DELETE CASCADE;

UPDATE job_posting    SET owner_id = (SELECT id FROM app_user ORDER BY id LIMIT 1);
UPDATE contact        SET owner_id = (SELECT id FROM app_user ORDER BY id LIMIT 1);
UPDATE category       SET owner_id = (SELECT id FROM app_user ORDER BY id LIMIT 1);
UPDATE calendar_event SET owner_id = (SELECT id FROM app_user ORDER BY id LIMIT 1);

ALTER TABLE job_posting    ALTER COLUMN owner_id SET NOT NULL;
ALTER TABLE contact        ALTER COLUMN owner_id SET NOT NULL;
ALTER TABLE category       ALTER COLUMN owner_id SET NOT NULL;
ALTER TABLE calendar_event ALTER COLUMN owner_id SET NOT NULL;

CREATE INDEX idx_job_posting_owner    ON job_posting (owner_id);
CREATE INDEX idx_contact_owner        ON contact (owner_id);
CREATE INDEX idx_category_owner       ON category (owner_id);
CREATE INDEX idx_calendar_event_owner ON calendar_event (owner_id);

-- Kategori adı artık kullanıcı başına benzersiz (eskiden global).
ALTER TABLE category DROP CONSTRAINT uq_category_name;
CREATE UNIQUE INDEX uq_category_owner_name ON category (owner_id, lower(name));
