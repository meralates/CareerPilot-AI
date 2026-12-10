-- Settings: kullanıcı bazlı AI tercihleri ve parola değişiminde eski oturumları geçersiz kılan token sürümü.
-- Yalnızca EKLEME; mevcut satırlar varsayılanları alır, mevcut token'lar (sürüm 0) geçerli kalır.
ALTER TABLE app_user ADD COLUMN analysis_language VARCHAR(10) NOT NULL DEFAULT 'ENGLISH';
ALTER TABLE app_user ADD COLUMN analysis_detail VARCHAR(10) NOT NULL DEFAULT 'CONCISE';
ALTER TABLE app_user ADD COLUMN token_version INTEGER NOT NULL DEFAULT 0;
ALTER TABLE app_user ADD CONSTRAINT ck_app_user_analysis_language CHECK (analysis_language IN ('ENGLISH', 'TURKISH'));
ALTER TABLE app_user ADD CONSTRAINT ck_app_user_analysis_detail CHECK (analysis_detail IN ('CONCISE', 'DETAILED'));
