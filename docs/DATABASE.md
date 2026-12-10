# Veritabanı Tasarımı

Şema: `backend/src/main/resources/db/migration/V1__init_schema.sql` (Flyway). Bu doküman o migration'ın okunabilir özetidir — şema değiştiğinde önce migration, sonra bu doküman güncellenir.

## Sprint 2: `V2__profile_details_and_resume_storage.sql`

V1 **hiç değiştirilmedi** (kullanıcı kuralı: "uygulanmış migration dosyaları asla değiştirilmez") — tüm Sprint 2 şema ihtiyaçları ek bir migration ile karşılandı:

- **Yeni tablolar**: `education`, `work_experience`, `certificate` (hepsi `user_profile_id` FK `ON DELETE CASCADE`).
- **Yeni sütunlar**: `skill.learning_goal/target_date/category`, `project.responsibilities`, `resume.storage_key/content_type/file_size_bytes` (fiziksel PDF dosyasına referans — bkz. `ResumeStorageService`).
- **Yeni constraint**: `job_posting.work_mode` için `CHECK (work_mode IN ('REMOTE','HYBRID','ON_SITE') OR work_mode IS NULL)`.
- **Seed data**: `category` tablosuna 5 varsayılan network kategorisi (`ON CONFLICT (name) DO NOTHING` ile — tekrar çalıştırılabilir).

## Sprint 3A: `V3__cv_ai_parsing.sql`

V1/V2 **hiç değiştirilmedi** — AI altyapısı ve CV ayrıştırma için iki yeni tablo eklendi:

- **`language`**: yeni bir CV kategorisi — `Skill`'den kasıtlı olarak ayrı (dil yeterliliği CV'de belirtilen bir seviyedir, `Skill`'in 0..5 öğrenme-ilerleme ölçeğiyle aynı şey değildir). `(user_profile_id, name)` üzerinde unique constraint, `user_profile_id` `ON DELETE CASCADE`.
- **`resume_parse_result`**: bir `Resume` sürümü için AI CV ayrıştırma sonucunun onay/önizleme bekleme kaydı. `extracted_data` (AI'nin doğrulanmış JSON çıktısı) **hiçbir zaman** doğrudan `Education`/`WorkExperience`/`Skill`/... tablolarına yazılmaz — yalnızca kullanıcının onayladığı alt küme, uygulama katmanında (`CvParsingService.apply()`) mevcut servislerin `create()` metodlarıyla eklenir. `resume_id` `ON DELETE CASCADE` (CV silinirse ayrıştırma geçmişi de anlamını kaybeder).

### `cache_key` üzerinde kısmi (partial) unique index
`job_analysis.cache_key` gibi tam bir `UNIQUE` constraint **kullanılmadı** — `resume_parse_result` tablosunda hem `SUCCESS` hem `FAILED` satırlar aynı `cache_key`'e sahip olabilir (bir AI çağrısı başarısız olup kullanıcı tekrar denediğinde). Bunun yerine:
```sql
CREATE UNIQUE INDEX uq_resume_parse_result_cache_key ON resume_parse_result (cache_key) WHERE status = 'SUCCESS';
```
Bu, yalnızca **başarılı** sonuçların önbellek olarak eşsiz olmasını sağlar (aynı resume/model/prompt için gereksiz AI çağrısını önler) ve başarısız bir denemenin aynı girdilerle yeniden denenmesini **hiçbir zaman** engellemez — tam bir `UNIQUE` constraint bu ikinci davranışı (retry) kıracaktı.

## Sprint 3B: `V4__job_analysis_scoring.sql`

V1/V2/V3 **hiç değiştirilmedi** — Sprint 1'den beri entity-only duran `job_analysis`/`requirement` tabloları AI iş ilanı uyumluluk analizi (FR-04) için genişletildi:

- **`job_analysis`**: `status` (`SUCCESS`/`FAILED`), `outdated` (ilan/profil o analizden sonra değiştiyse `true`), `error_message`/`input_tokens`/`output_tokens` (bkz. `resume_parse_result` ile aynı desen), ve `experience_eligibility`/`education_eligibility`/`language_eligibility` (her biri `RequirementMatchStatus` değerlerinden biri veya `null` — o kategoride hiç zorunlu gereksinim yoksa).
- **`job_analysis.cache_key` tam `UNIQUE`'den kısmi unique index'e geçti** — `uq_job_analysis_cache_key ON job_analysis (cache_key) WHERE status = 'SUCCESS'` (`resume_parse_result`'ın V3'teki deseniyle birebir aynı). Bu, Sprint 3A'da gerçek bir API çağrısıyla bulunan `resume_parse_result` hatasının (bkz. `docs/CHALLENGES.md` #19) burada hiç yaşanmamasını sağladı: tam bir `UNIQUE` constraint hem başarısız bir denemenin yeniden denenmesini engeller hem de force re-analysis'te aynı transaction içinde delete+insert flush sırası çatışmasına yol açardı.
- **`requirement`**: `name` (gereksinim adı — `requirement_text` artık yalnızca açıklama), `minimum_level` (ilanda açıkça belirtilmişse minimum deneyim/seviye, serbest metin, nullable — hiç uydurulmaz). `category` CHECK'i `CERTIFICATION` ve `SOFT_SKILL` ile genişletildi (toplam 6 kategori: `SKILL`/`EXPERIENCE`/`EDUCATION`/`LANGUAGE`/`CERTIFICATION`/`SOFT_SKILL`).

## Sprint 3C: `V5__cv_optimization_and_interview_prep.sql`

V1/V2/V3/V4 **hiç değiştirilmedi** — Sprint 1'den beri entity-only duran `preparation` tablosu (hiçbir servis hiç yazmamıştı) AI CV Optimizer (FR-09) ve Interview Preparation (FR-10) için genişletildi:

- **`preparation.content` artık nullable** — V1'de `NOT NULL`'dı, ama `FAILED` bir AI denemesinin saklayacak bir yapısal içeriği yoktur (bkz. `job_analysis`/`resume_parse_result`'ın aynı deseni).
- **Yeni sütunlar**: `model_used`/`prompt_version`/`cache_key`/`profile_version_hash`/`status`/`outdated`/`error_message`/`input_tokens`/`output_tokens` — `job_analysis`'a V4'te eklenen sütun setiyle birebir aynı (bkz. aşağıda). `content`, türe göre doğrulanmış bir öneri (`RecommendationResponse[]`, CV_SUGGESTION) veya çalışma konusu (`StudyTopicResponse[]`, INTERVIEW_GUIDE) listesinin JSON serisidir — `resume_parse_result.extracted_data` ile aynı "doğrulanmış AI çıktısını JSON olarak sakla" deseni; ayrı bir `recommendation`/`study_topic` tablosu **bilinçli olarak açılmadı** (gereksiz mühendislik karmaşıklığından kaçınma ilkesi — bu listeler bağımsız sorgulanmaz, her zaman sahibi `Preparation` kaydıyla birlikte okunur/yazılır).
- **`preparation.cache_key` baştan kısmi unique index ile tasarlandı** (`uq_preparation_cache_key ON preparation (cache_key) WHERE status = 'SUCCESS'`) — Sprint 3A'nın tam `UNIQUE` constraint hatasının (bkz. `docs/CHALLENGES.md` #19) burada hiç tekrarlanmaması için V4'teki `job_analysis` deseni doğrudan uygulandı, hiçbir ara adımda tam constraint denenmedi.
- **Yeni index**: `idx_preparation_job_posting_type (job_posting_id, type)` — "bu ilan + bu tür için en son sonuç" ana okuma yolunu hızlandırır.

CV Optimizer'ın önbellek anahtarı ilan metni + seçilen Application CV metni + profil özeti + model/prompt sürümü + (varsa) en son Job Analysis'in `cache_key`'inden hesaplanır; Interview Preparation'ınki aynıdır, yalnızca CV sürümü olmadan (ilan metni + profil özeti + model/prompt + varsa analiz). Her ikisi de `getLatest()` çağrıldığında güncel durumla karşılaştırılıp `outdated` işaretlenir — ayrı bir senkronizasyon job'ı yok (query-time, mevcut Calendar/Insights kararıyla tutarlı).

## Sprint 3D: `V6__ai_career_roadmap.sql`

V1-V5 **hiç değiştirilmedi** — Sprint 1'den beri entity-only duran `roadmap` tablosu (hiçbir servis hiç yazmamıştı) AI Career Roadmap (FR-07) için genişletildi; `roadmap_task` tablosunda **hiçbir şema değişikliği yapılmadı** — mevcut sütunları (`topic`/`status`/`linked_skill_id`/`linked_project_id`/`due_date`) zaten "practical tasks"ı birebir karşılıyordu.

- **`roadmap`**: `prompt_version`/`cache_key`/`profile_version_hash`/`status`/`outdated`/`error_message`/`input_tokens`/`output_tokens` — `job_analysis`/`preparation` ile birebir aynı set. `content` (nullable TEXT) ay bazlı betimsel içeriğin (objective/prioritySkills/technicalSubtopics/suggestedPortfolioProjects/completionCriteria/skillGapRationale) JSON serisini tutar — "practical tasks" bilinçli olarak burada DEĞİL, ayrı `roadmap_task` satırlarında tutulur (kullanıcı onları işaretleyebilsin, ilerleme yüzdesi bu satırlardan deterministik hesaplanabilsin diye). `source_job_posting_ids` (nullable TEXT, virgülle ayrılmış kimlikler) — roadmap üretilirken (varsa) dahil edilen Bulk Job Analysis seçimini hem görüntüleme hem outdated kontrolü için saklar.
- **`roadmap.cache_key` baştan kısmi unique index ile tasarlandı** (`uq_roadmap_cache_key ... WHERE status='SUCCESS'`) — V4/V5'teki desenin aynısı, Sprint 3A'nın tam `UNIQUE` constraint hatası (CHALLENGES.md #19) hiçbir ara adımda tekrarlanmadı.
- Bulk Job Analysis (FR-06) **hiçbir yeni tablo gerektirmedi** — tamamen mevcut `job_analysis`/`requirement` satırları üzerinden, istek anında (request-time) deterministik olarak hesaplanır ve hiçbir yerde saklanmaz (AI çağrısı içermediği için önbelleğe almanın maliyet avantajı yok; her çağrıda güncel veriyle yeniden hesaplanması ücretsiz ve her zaman tutarlıdır).

## ERD

```mermaid
erDiagram
    USER_PROFILE ||--o{ RESUME : "has versions"
    USER_PROFILE ||--o{ SKILL : "tracks"
    USER_PROFILE ||--o{ PROJECT : "owns"
    USER_PROFILE ||--o{ ROADMAP : "generates"
    SKILL ||--o{ SKILL_RESOURCE : "has"
    PROJECT }o--o{ SKILL : "project_skill"

    CATEGORY }o--o{ CONTACT : "contact_category"
    CONTACT ||--o{ INTERACTION : "has"
    CONTACT ||--o{ REFERRAL : "has"

    JOB_POSTING ||--o{ APPLICATION : "receives"
    APPLICATION ||--o{ STATUS_EVENT : "history"
    APPLICATION }o--o| RESUME : "uses (nullable)"
    APPLICATION }o--o| CONTACT : "referral (nullable)"

    JOB_POSTING ||--o{ JOB_ANALYSIS : "analyzed by"
    JOB_ANALYSIS }o--|| RESUME : "against version"
    JOB_ANALYSIS ||--o{ REQUIREMENT : "has"
    JOB_POSTING ||--o{ PREPARATION : "has"
    JOB_ANALYSIS |o--o{ PREPARATION : "optional source"
    RESUME |o--o{ PREPARATION : "optional source"

    ROADMAP ||--o{ ROADMAP_TASK : "has"
    ROADMAP_TASK }o--o| SKILL : "linked (nullable)"
    ROADMAP_TASK }o--o| PROJECT : "linked (nullable)"

    USER_PROFILE ||--o{ LANGUAGE : "speaks"
    RESUME ||--o{ RESUME_PARSE_RESULT : "AI parse attempts"
```

`CALENDAR_EVENT` ve Application Insights hesaplamaları ERD'de ayrı varlık olarak görünmez — bkz. aşağıdaki "Query-time aggregation" bölümü.

## Tasarım kararları

### Resume ↔ Application: tek yönlü ilişki
`Application.resume_id` → `Resume.id`. `Resume` tablosunda `Application`'a geri referans **yoktur**. Master CV ve Application CV, `Resume.type` alanıyla ayrılan bağımsız sürümlerdir; hangi CV'nin hangi başvuruda kullanıldığı yalnızca `Application` tarafından bilinir.

### Job ↔ Network döngüsel bağımlılığının önlenmesi
`Application.referral_contact_id` (nullable FK → `Contact`) tek referans noktasıdır. `Referral` tablosu bir başvuruya FK tutmaz — genel bir "bu kişiyle referans süreci" kaydıdır (`contact_id` + `status` + `referral_date`). Böylece `job` modülü `network`'e bağımlıdır ama tersi değildir.

### Requirement: kaynak kanıt vs kullanıcı kanıtı
`source_evidence` (ilan metninden alınan kanıt) ve `user_evidence` (kullanıcının CV/portföy/yetkinlik kanıtı) kasıtlı olarak ayrı sütunlardır — AI'nin hangi bilgiyi nereden çıkardığı asla karıştırılmaz.

### Preparation: çoklu, opsiyonel bağlam
`job_posting_id` zorunlu; `job_analysis_id` ve `resume_id` nullable. Bir mülakat rehberi, ayrı bir AI analizi veya belirli bir CV sürümü olmadan da (yalnızca ilan + profil bağlamından) üretilebilir.

### Roadmap: betimsel içerik (JSON) vs sahici görevler (satır)
Bir ayın betimsel alanları (`objective`/`prioritySkills`/...) `roadmap.content`'te JSON olarak saklanır — bunlar hiç bağımsız sorgulanmadığı için ayrı tablo açmak gereksiz mühendislik karmaşıklığı olurdu. "Practical tasks" ise kasıtlı olarak ayrı `roadmap_task` satırlarıdır: kullanıcı onları işaretleyebilsin (`status`), ilerleme yüzdesi bu satırlardan backend'de deterministik hesaplanabilsin diye. `linked_skill_id`/`linked_project_id`, AI'nin önerdiği bir görev **yalnızca** profildeki mevcut bir Skill/Project'le birebir (büyük/küçük harf duyarsız) ad eşleşmesi varsa doldurulur — eşleşme yoksa `null` kalır, hiçbir zaman yeni bir Skill/Project otomatik oluşturulmaz.

### Application Insights gerçek başvuru filtresi
`status = 'SAVED'` olan kayıtlar **henüz başvurulmamış** demektir; Insights hesaplamaları her zaman `status <> 'SAVED'` filtresiyle çalışır. `idx_application_status` bu filtreyi hızlandırır.

### V7 (Sprint 4): geri dönüş kaynağı, planlanan mülakat, manuel takvim alanları
- `status_event.response_source` (`USER_UPDATE` | `COMPANY_RESPONSE` | `AUTO_ACKNOWLEDGEMENT`, NOT NULL, varsayılan `USER_UPDATE`, CHECK): durum değişikliğini kimin yaptığını ayırır. Mevcut kayıtlar `USER_UPDATE` kalır — **geçmişe dönük şirket geri dönüşü uydurulmaz**. Response Rate yalnızca `COMPANY_RESPONSE` sayar.
- `status_event.scheduled_at TIMESTAMPTZ` (nullable) + kısmi index `idx_status_event_scheduled_at`: INTERVIEW kaydının **planlanan** zamanı. `event_at` yalnızca "durum değişikliğinin kaydedildiği an"dır; önceden mülakat tarihi olarak kullanılması hatalıydı.
- `calendar_event`: `event_type` (CHECK, varsayılan `PERSONAL`), `event_time TIME` (nullable; tüm gün = null), `job_posting_id` / `contact_id` (nullable FK, **`ON DELETE SET NULL`** — ilişkili kayıt silinirse etkinlik kalır, bağlantı boşalır). `notes` sütunu API'de `description` olarak sunulur.
- `idx_skill_target_date`: öğrenme hedefi tarih aralığı sorguları için.
- Tablo/sütun eklenmedi: otomatik takvim olayları ve Insights hâlâ query-time hesaplanır.

### İlk geri dönüş / mülakat tarihi: tek kaynak
Bu tarihler ayrı sütunlar olarak **tekrarlanmaz** — `status_event` tablosundaki tarihli durum geçmişinden türetilir (ör. "ilk geri dönüş" = `status NOT IN ('SAVED','APPLIED')` olan ilk event; "mülakat tarihi" = `status = 'INTERVIEW'` olan event). `idx_status_event_application_event_at (application_id, event_at)` bu sorguları destekler.

### Query-time aggregation (Calendar & Insights)
- **Career Calendar**: `calendar_event` tablosu yalnızca **manuel** eklenen etkinlikleri tutar. Başvuru son tarihleri (`job_posting.deadline`), mülakat/durum tarihleri (`status_event`), network takip tarihleri (`interaction.follow_up_date`) ve öğrenme hedefleri (`roadmap_task.due_date`) ayrı bir senkronizasyon tablosu olmadan, sorgu zamanında bu tablolardan birleştirilir.
- **Application Insights**: Kendi tablosu yoktur; `application` + `status_event` üzerinden dinamik hesaplanır. Dashboard da aynı şekilde yalnızca okur.
- **Takip tarihi kuralı** (`FollowUpService`, takvim ve dashboard ortak): aynı kişiyle takip tarihinde/sonrasında başka bir görüşme kaydedildiyse takip "tamamlanmış" sayılır; INACTIVE kişilerin takipleri hatırlatılmaz.

Bu, hem onaylanan "query-time aggregation" kararıyla hem de "gereksiz mühendislik karmaşıklığından kaçın" ilkesiyle uyumludur: ekstra senkronizasyon kodu/tutarlılık riski yoktur.

### Silme davranışları (ON DELETE)
| İlişki | Davranış | Gerekçe |
|---|---|---|
| `resume/skill/project.user_profile_id` | CASCADE | Alt kayıtlar profile tamamen bağımlı (sahiplik ilişkisi). |
| `skill_resource.skill_id`, `project_skill.*`, `contact_category.*` | CASCADE | Saf sahiplik / join tablosu. |
| `interaction.contact_id`, `referral.contact_id` | CASCADE | Kişiye bağımlı geçmiş. |
| `application.resume_id` | SET NULL | CV silinse de başvuru geçmişi kaybolmaz. |
| `application.referral_contact_id` | SET NULL | Kişi silinse de başvuru kaydı kalır. |
| `job_analysis.resume_id`, `.job_posting_id` | CASCADE | Analiz, belirli bir CV/ilan anlık görüntüsüne bağlıdır; o kaynak silinirse analiz anlamını kaybeder. |
| `requirement.job_analysis_id` | CASCADE | Analize sahiplik ilişkisiyle bağlı. |
| `preparation.job_posting_id` | CASCADE | İlan silinirse hazırlık da silinir. |
| `preparation.job_analysis_id`, `.resume_id` | SET NULL | Opsiyonel bağlam; kaynağı silinse de hazırlık içeriği kalır. |
| `roadmap_task.linked_skill_id`, `.linked_project_id` | SET NULL | Çapraz referans, sahiplik değil. |
| `language.user_profile_id` | CASCADE | Alt kayıt profile tamamen bağımlı (sahiplik ilişkisi). |
| `resume_parse_result.resume_id` | CASCADE | Ayrıştırma sonucu belirli bir CV sürümüne bağlıdır; CV silinirse anlamını kaybeder. |
| Diğer tüm `*_id NOT NULL` FK'ler | CASCADE | Üst kayıt silinirse alt kayıt da anlamını kaybeder. |

### Unique constraint'ler
- `skill (user_profile_id, name)` — aynı kullanıcı aynı yetkinliği iki kez kaydedemez.
- `category (name)` — kategori adları tekil.
- `job_analysis (cache_key)` — aynı ilan/CV/profil sürümü/prompt kombinasyonu için analiz tekrar üretilmez, önbellekten döner (NFR-02/03). V4'ten itibaren `resume_parse_result` ile aynı şekilde **kısmi** unique index (yalnızca `status = 'SUCCESS'`).
- `language (user_profile_id, name)` — aynı kullanıcı aynı dili iki kez kaydedemez.
- `resume_parse_result (cache_key)` — yalnızca `status = 'SUCCESS'` için **kısmi** unique index (bkz. Sprint 3A bölümü yukarıda) — `job_analysis.cache_key`'den farklı olarak tam constraint değil.
- `preparation (cache_key)` — yalnızca `status = 'SUCCESS'` için **kısmi** unique index (bkz. Sprint 3C bölümü yukarıda); CV Optimizer/Interview Preparation sonuçlarının aynı girdilerle gereksiz AI çağrısı yapmasını önler.
- `roadmap (cache_key)` — yalnızca `status = 'SUCCESS'` için **kısmi** unique index (bkz. Sprint 3D bölümü yukarıda); AI Career Roadmap'in aynı hedef/profil/seçim durumuyla gereksiz AI çağrısı yapmasını önler.

### Enum temsili
Tüm durum/kategori alanları `VARCHAR + CHECK` ile temsil edilir (native Postgres `ENUM` değil) — yeni bir değer eklemek `ALTER TYPE` yerine sıradan bir migration ile yapılabilir.

## Sprint 5: `V8__skill_learning_goal_separation.sql`

Yalnızca **ekleme** yapar; hiçbir mevcut kayıt silinmez/yeniden oluşturulmaz.

- `skill.is_learning_goal BOOLEAN NOT NULL DEFAULT FALSE` — Skill envanteri (My Skills) ile Learning Goal ayrımı. Geriye dönük doldurma: `learning_status <> 'NOT_STARTED'` **veya** `learning_goal`/`target_date` dolu **veya** `skill_resource` kaydı olan yetkinlikler `TRUE`; diğerleri (yalnızca varsayılan değerli) `FALSE`. Kısmi indeks `idx_skill_learning_goal`. `current_level` hiçbir zaman otomatik değişmez.
- `user_profile`: `email, phone, location, linkedin_url, github_url, website_url` (nullable), `professional_summary TEXT` (kullanıcının elle yazdığı özet; NULL ise özet veriden deterministik üretilir), `photo_storage_key`, `photo_content_type` (fotoğraf dosyası CV volume'unun `photos/` alt dizininde, UUID adlı).
- Dashboard "Active Learning Goals" = `is_learning_goal AND learning_status = 'IN_PROGRESS'`; Calendar yalnızca `is_learning_goal` kayıtlarının `target_date`'ini gösterir.
- Gerçek veride doğrulama: 4 skill → 1 öğrenme hedefi (Spring Boot, IN_PROGRESS) korundu, 3'ü envanter; tüm tablolarda içerik hash'i eski sütunlar için değişmedi.

## V9 — Çok kullanıcılı sahiplik (Sprint 5, ADR-0006)
- Yeni `app_user` (id, email, password_hash BCrypt, first_name, last_name, created_at, updated_at); benzersiz indeks `lower(email)`. Legacy hesap parolası `"!"` ile açılır (giriş yapılamaz) ve uygulama açılışında `LegacyUserBootstrap` eski `APP_AUTH_PASSWORD_HASH` özetini tek seferlik aktarır.
- `user_profile.user_id` (NOT NULL, UNIQUE, FK → app_user ON DELETE CASCADE); `job_posting`, `contact`, `category`, `calendar_event` için `owner_id` (NOT NULL, FK ON DELETE CASCADE, indeksli). Diğer tablolar sahipliği bu köklerden (profil/ilan/kişi) devralır.
- `category` adı artık kullanıcı başınadır: `uq_category_name` kaldırıldı, yerine `uq_category_owner_name (owner_id, lower(name))`. Varsayılan 5 kategori her yeni kullanıcıya `UserRegisteredEvent` ile açılır.
- Geriye dönük doldurma: mevcut tüm kayıtlar legacy hesaba bağlandı; migration `APP_LEGACY_EMAIL` boşken ve veri varsa durur (sahipsiz veri bırakmaz).

## V10 — Smart jobs, roadmap kontrolü, kariyer istihbaratı (Sprint 6, yalnızca ekleme)
- `job_posting` + `employment_type`, `experience_requirements`, `technical_requirements` (JSON metin), `source`, `import_origin` (MANUAL|SMART_IMPORT|BULK_IMPORT|DISCOVERY), `external_id`.
- `roadmap` + `title` (geriye dönük "Career roadmap: <rol>"), `origin` (AI|MANUAL), `lifecycle` (ACTIVE|COMPLETED|ARCHIVED), `weekly_study_hours`, `start_date`, `personal_objectives`.
- Yeni `roadmap_skill_target` (roadmap_id ON DELETE CASCADE, skill_id ON DELETE SET NULL, skill_name, desired_level), `roadmap_topic` (roadmap_id CASCADE, month_index, title, priority, origin).
- `roadmap_task` + `topic_id` (SET NULL), `week_index` 1–5, `priority`, `notes`, `origin`, `user_modified`, `completed_at`; `topic` VARCHAR(300).
- `application` + `rejection_reason` (CHECK enum), `company_feedback`.
- Yeni `career_report` (owner_id → app_user CASCADE, generated_at, model_used, prompt_version, cache_key, tokenlar, content, data_snapshot).
Gerçek veri korundu: öncesi `pg_dump` yedeği, satır sayıları öncesi/sonrası aynı (app_user 1, skill 25, roadmap 3, roadmap_task 28, resume 1).

## V11 — Unified opportunity analysis (Sprint 7, yalnızca ekleme)
- `job_posting` + `draft` BOOLEAN NOT NULL DEFAULT FALSE, `content_hash` VARCHAR(64); `import_origin` CHECK kısıtına `OPPORTUNITY` eklendi; indeks `idx_job_posting_owner_content_hash (owner_id, content_hash)`.
- Yeni `opportunity_analysis` (owner_id → app_user CASCADE, job_posting_id UNIQUE → job_posting CASCADE, job_analysis_id, profile_version_hash, strategy_json, model_used, prompt_version, token sayıları, latency_ms, zaman damgaları).
- Taslak ilanlar (`draft = true`) liste, takvim ve deadline sorgularından hariç tutulur; kariyer önerilerine dahildir.

## V12 — Requirement groups and evidence basis (Sprint 7 Final Quality, yalnızca ekleme)
- `requirement` + `alternative_group` VARCHAR(40) NULL ("A OR B" gereksinimlerinin ortak etiketi; aynı etiket tek puan birimi), `evidence_basis` VARCHAR(20) NULL CHECK (`DIRECT`, `SELF_RATED`, `RELATED`, `NONE`). Eski satırlar NULL kalır; sessizce değiştirilmez.

## V13 — Opportunity analysis versions (Final Release Fix)
- `opportunity_analysis`: `uq_opportunity_analysis_job` (ilan başına tek satır) kaldırıldı, `rules_version` VARCHAR(20) NULL eklendi, indeks `idx_opportunity_analysis_job (job_posting_id, updated_at DESC)`. Her analiz sürümü ayrı satır; mevcut satırlar değişmez.

## V14 — Kullanıcı AI tercihleri ve token sürümü (yalnızca ekleme)

`app_user`: `analysis_language` (varsayılan `ENGLISH`), `analysis_detail` (varsayılan `CONCISE`), `token_version` (varsayılan 0; parola değişince artar, JWT `ver` claim'i eşleşmeli). CHECK kısıtları ile; mevcut veriler değişmez.
