-- Sprint 4: Dashboard, Career Calendar and Application Insights.
-- Önceki migration'lar değiştirilmez; yalnızca eklemeler yapılır.

-- ---------------------------------------------------------------------------
-- job module: durum geçmişinde "kim güncelledi" ayrımı ve planlanan mülakat zamanı
-- ---------------------------------------------------------------------------
-- response_source: bir durum değişikliğinin kullanıcının kendi güncellemesi mi, şirketten gelen gerçek
-- bir geri dönüş mü, yoksa otomatik "başvurunuz alındı" bildirimi mi olduğunu ayırır. Insights'taki
-- Response Rate yalnızca COMPANY_RESPONSE kayıtlarını sayar. Mevcut kayıtlar USER_UPDATE sayılır
-- (geçmişe dönük olarak şirket geri dönüşü uydurulmaz).
ALTER TABLE status_event
    ADD COLUMN response_source VARCHAR(25) NOT NULL DEFAULT 'USER_UPDATE'
        CONSTRAINT chk_status_event_response_source
        CHECK (response_source IN ('USER_UPDATE', 'COMPANY_RESPONSE', 'AUTO_ACKNOWLEDGEMENT'));

-- scheduled_at: INTERVIEW kayıtları için planlanan mülakat zamanı (event_at yalnızca "durum değişikliği
-- kaydedildiği an"dır). Takvim ve Dashboard "Upcoming Interviews" bu sütunu okur; ayrı takvim tablosu yok.
ALTER TABLE status_event ADD COLUMN scheduled_at TIMESTAMPTZ;
CREATE INDEX idx_status_event_scheduled_at ON status_event (scheduled_at) WHERE scheduled_at IS NOT NULL;

-- ---------------------------------------------------------------------------
-- calendar module: yalnızca MANUEL etkinlikler (otomatik olanlar query-time aggregation)
-- ---------------------------------------------------------------------------
ALTER TABLE calendar_event
    ADD COLUMN event_type VARCHAR(30) NOT NULL DEFAULT 'PERSONAL'
        CONSTRAINT chk_calendar_event_type
        CHECK (event_type IN ('APPLICATION_DEADLINE', 'INTERVIEW', 'NETWORK_FOLLOW_UP', 'LEARNING_DEADLINE', 'PERSONAL'));
ALTER TABLE calendar_event ADD COLUMN event_time TIME;
-- İlişkili ilan/kişi silinirse etkinlik kaybolmaz, yalnızca bağlantı boşalır.
ALTER TABLE calendar_event ADD COLUMN job_posting_id BIGINT REFERENCES job_posting (id) ON DELETE SET NULL;
ALTER TABLE calendar_event ADD COLUMN contact_id BIGINT REFERENCES contact (id) ON DELETE SET NULL;
CREATE INDEX idx_calendar_event_job_posting ON calendar_event (job_posting_id);
CREATE INDEX idx_calendar_event_contact ON calendar_event (contact_id);

-- Sorgu desteği: takip tarihi / öğrenme hedef tarihi aralık sorguları
CREATE INDEX idx_skill_target_date ON skill (target_date);
