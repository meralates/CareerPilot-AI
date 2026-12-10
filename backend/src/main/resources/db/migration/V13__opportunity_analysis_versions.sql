-- Final release: analiz geçmişi korunur. Kurallar/prompt/profil değiştiğinde yeni analiz YENİ satır olur,
-- eski satır silinmez; bu yüzden "ilan başına tek satır" kısıtı kaldırılır. Mevcut satırların rules_version'ı NULL
-- kalır (eski kurallarla üretilmiştir) ve veri değiştirilmez.
ALTER TABLE opportunity_analysis DROP CONSTRAINT uq_opportunity_analysis_job;
ALTER TABLE opportunity_analysis ADD COLUMN rules_version VARCHAR(20);
CREATE INDEX idx_opportunity_analysis_job ON opportunity_analysis (job_posting_id, updated_at DESC);
