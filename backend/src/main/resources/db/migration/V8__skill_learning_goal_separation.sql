-- Sprint 5: Skill inventory (My Skills) ile Learning Goal ayrımı.
-- Bir yetkinlik artık yalnızca kullanıcı açıkça öğrenme hedefi oluşturduğunda öğrenme hedefidir.
-- Mevcut kayıtlar silinmez/yeniden oluşturulmaz; yalnızca yeni bir bayrak eklenir ve gerçekten
-- öğrenme hedefi olarak kullanılmış kayıtlar (başlamış/tamamlanmış durum, hedef metni, hedef tarih
-- veya öğrenme kaynağı olanlar) için geriye dönük işaretlenir. NOT_STARTED varsayılan satırlar
-- yalnızca envanter kaydı olarak kalır.
ALTER TABLE skill ADD COLUMN is_learning_goal BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE skill s
SET is_learning_goal = TRUE
WHERE s.learning_status <> 'NOT_STARTED'
   OR s.learning_goal IS NOT NULL
   OR s.target_date IS NOT NULL
   OR EXISTS (SELECT 1 FROM skill_resource r WHERE r.skill_id = s.id);

CREATE INDEX idx_skill_learning_goal ON skill (user_profile_id) WHERE is_learning_goal;

-- Sprint 5: profil iletişim bilgileri, profesyonel linkler, özet ve profil fotoğrafı.
-- Tüm sütunlar nullable: mevcut user_profile satırları olduğu gibi korunur.
ALTER TABLE user_profile ADD COLUMN email VARCHAR(254);
ALTER TABLE user_profile ADD COLUMN phone VARCHAR(40);
ALTER TABLE user_profile ADD COLUMN location VARCHAR(150);
ALTER TABLE user_profile ADD COLUMN linkedin_url VARCHAR(300);
ALTER TABLE user_profile ADD COLUMN github_url VARCHAR(300);
ALTER TABLE user_profile ADD COLUMN website_url VARCHAR(300);
-- Kullanıcının elle yazdığı özet; NULL ise özet veriden deterministik olarak üretilir (AI çağrısı yok).
ALTER TABLE user_profile ADD COLUMN professional_summary TEXT;
-- Fotoğraf yalnızca yetkili endpoint üzerinden servis edilir; dosya adı UUID tabanlıdır.
ALTER TABLE user_profile ADD COLUMN photo_storage_key VARCHAR(100);
ALTER TABLE user_profile ADD COLUMN photo_content_type VARCHAR(50);
