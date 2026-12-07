# ADR-0004: Şema ilişki yönleri ve silme davranışları

**Tarih:** 2026-12-07

## Bağlam
Onaylanan veri modeli kuralları: Resume/Application arasında gereksiz çift yönlü FK kurulmayacak; entity ilişkileri, unique constraint, index, nullability ve silme davranışları açıkça tanımlanacak; tüm iş kuralları backend'de yönetilecek.

## Karar
Ayrıntılı gerekçe ve tam tablo [`docs/DATABASE.md`](../DATABASE.md) içindedir. Özet ilkeler:

1. **Sahiplik ilişkileri → CASCADE.** Bir entity başka birine yalnızca o var olduğu için varsa (örn. `Skill` → `UserProfile`, `SkillResource` → `Skill`), üst silinince alt da silinir.
2. **Çapraz referanslar (nullable) → SET NULL.** Bir entity başka birini *kullanıyorsa* ama ona sahip değilse (örn. `Application.resume_id`, `Application.referral_contact_id`, `Preparation.job_analysis_id/resume_id`, `RoadmapTask.linked_skill_id/linked_project_id`), kaynak silinse de bağımlı kayıt kaybolmaz — yalnızca referansı boşalır.
3. **Analiz anlık görüntüleri → CASCADE (istisna).** `JobAnalysis.resume_id` ve `.job_posting_id` NOT NULL + CASCADE'dir: bir analiz belirli bir CV/ilan anlık görüntüsüne o kadar sıkı bağlıdır ki kaynağı silinirse analiz de anlamını kaybeder (SET NULL burada NOT NULL kısıtıyla zaten mümkün değildir).
4. **job ↔ network döngüsel bağımlılığı kırıldı.** `Referral` tablosunda `application_id` yoktur; tek yön `Application.referral_contact_id → Contact.id`dir (bkz. ADR arka planı için `docs/DATABASE.md`).
5. **Enum'lar `VARCHAR + CHECK`**, native Postgres `ENUM` değil — yeni değer eklemek sıradan bir `ALTER TABLE ... ADD CONSTRAINT` migration'ıdır.

## Sonuçlar
- Hibernate `ddl-auto: validate` ile 20 entity, Flyway'in oluşturduğu şemaya karşı Sprint 1'de doğrulandı — şema ile entity tanımları arasında sapma yoktur.
- Gelecekte yeni bir ilişki eklenirken bu dört kategoriden (sahiplik/çapraz referans/anlık görüntü/enum) hangisine girdiği belirlenip buradaki örüntü izlenmelidir.
