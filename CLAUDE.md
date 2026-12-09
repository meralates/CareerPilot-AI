# CareerPilot AI — Proje Rehberi

AI destekli kişisel kariyer yönetim platformu. Gereksinim kaynağı: [`docs/CareerPilot_AI_Proje_Dokumani_v0.3.docx`](docs/CareerPilot_AI_Proje_Dokumani_v0.3.docx) ([okunabilir Markdown kopyası](docs/CareerPilot_AI_Proje_Dokumani_v0.3.md)).

Geliştirme hedefi: **10 Aralık 2026**. Ödev teslimi: **12 Aralık 2026, 12:00**.

## Teknoloji yığını (onaysız değiştirilemez)

- Backend: Java 21, Spring Boot 4.0.10 (bkz. ADR-0001 — bu tarihte start.spring.io yalnızca Boot ≥4.0.0 üretebiliyor), Maven + Maven Wrapper, modüler monolit (package-by-feature)
- Frontend: React, TypeScript, Vite, Tailwind CSS v4, shadcn/ui, Recharts, Vite PWA Plugin — görsel tasarım dili için bkz. [`docs/DESIGN_SYSTEM.md`](docs/DESIGN_SYSTEM.md)
- Database: PostgreSQL (Docker Compose üzerinden, host port 5433)
- Migration: Flyway
- AI: OpenRouter API (model ortam değişkeninden konfigüre edilir — bkz. "Onaylanan teknik kararlar")
- PDF: Apache PDFBox (metin çıkarma; OCR kapsam dışı)
- DevOps: Docker, GitHub
- Deployment: Railway (gerektiğinde)

## Çalışma kuralları

- Dokümandaki gereksinimlere ve sprint planına bağlı kal.
- Kapsam veya teknoloji yığınını kullanıcı onayı olmadan değiştirme.
- Clean Code ve SOLID prensiplerini gözet; modüler, sürdürülebilir, test edilebilir kod yaz.
- Gereksiz mühendislik karmaşıklığından kaçın.
- API anahtarlarını/şifreleri kaynak koda ekleme — yalnızca ortam değişkeni (`.env`, repoya girmez).
- AI çıktılarında doğrulama ve hata yönetimi uygula; AI kanıtsız başarı/seviye uydurmaz, sonuç işe alım garantisi değildir.
- Gerçekleşmeyen testleri başarılı olarak raporlama.
- Her sprint sonunda değişiklikleri, test sonuçlarını ve problemleri raporla (`docs/sprint-reports/`).
- Teknik kararları ve zorlukları dokümante et (`docs/decisions/`, `docs/CHALLENGES.md`, `docs/DEVELOPMENT_LOG.md`).
- Kullanıcıyla Türkçe iletişim kur; kod/sınıf/değişken/metot isimleri İngilizce.
- Arayüz dili: **İngilizce** (onaylandı).
- Onay olmadan commit, push veya deployment yapma.
- Yalnızca `CareerPilot-AI` klasöründe çalış; diğer projelere veya mevcut veritabanlarına müdahale etme.
- JDK kurulumu gibi sistem düzeyindeki işlemler için önceden izin iste.

## Onaylanan teknik kararlar (2026-12-07)

- **JDK**: Proje JDK 21 ile derlenir (keg-only `brew install openjdk@21`, sistem varsayılanı JDK 24 olarak kalır). Yerel (Docker dışı) derleme/çalıştırmada `JAVA_HOME` yalnızca ilgili komut için elle verilir (`export JAVA_HOME=.../openjdk@21/...`); global `JAVA_HOME`/`java_home` kaydı **değiştirilmez**. Docker image'ları zaten izole `eclipse-temurin:21` kullanır.
- **Spring Boot sürümü**: **4.0.10.RELEASE** — kullanıcı tarafından 2026-12-07'de açıkça onaylandı, **3.x'e geri dönülmeyecek** (bkz. ADR-0001). Gelecekteki Boot 4.x yükseltmeleri (örn. 4.1/4.2) için de aynı onay süreci (yeni ADR + kullanıcı onayı) izlenir.
- **Build**: Maven + Maven Wrapper (`./mvnw`).
- **Migration**: Flyway.
- **PostgreSQL**: Docker Compose, host port **5433** (yerel Postgres.app 5432'yi kullandığı için çakışmayı önlemek adına).
- **Mimari**: Spring Boot modüler monolit, package-by-feature.
- **AI modülü**: Merkezi `ai` modülü (Sprint 3A'da implemente edildi); OpenRouter model adı yalnızca ortam değişkeninden (`OPENROUTER_MODEL`) okunur, kaynak kodda hardcode edilmez.
- **Calendar**: Query-time aggregation (ayrı senkronize tablo yok).
- **Application Insights**: Dinamik hesaplama (ayrı tablo yok).
- **PWA cache**: Yalnızca statik dosyalar cache'lenir; API yanıtları cache'lenmez.
- **Auth (Sprint 5, ADR-0006 — kullanıcı onayladı 2026-12-09, ADR-0003'ün yerini aldı)**: Spring Security + JWT, **çok kullanıcılı** e-posta/parola kimliği (`app_user`, `POST /api/auth/register|login`, `GET /api/auth/me`; JWT subject = kullanıcı id'si). Her kayıt sahibine bağlıdır (`owner_id`/`user_id`); başkasının kaydına erişim **404** döner. Modüller sahiplik filtresini `common.CurrentUser` üzerinden uygular. Parola ≥ 8 karakter + en az bir harf ve bir rakam. E-posta doğrulama, OAuth, forgot-password **kapsam dışı**. Mevcut tek kullanıcılı veri V9 ile legacy hesaba (`APP_LEGACY_EMAIL`) bağlandı; eski `APP_AUTH_PASSWORD_HASH` tek seferlik o hesaba devredilir. AI cache anahtarlarına `userId` dahildir.
- **Skill / Learning Goal (Sprint 5, V8)**: `skill` = envanter; öğrenme hedefi yalnızca `is_learning_goal = true` olan kayıtlardır ve kullanıcı oluşturur. Hedefin tamamlanması `current_level`'i **asla** değiştirmez. Dashboard "aktif hedef" = bayrak + `IN_PROGRESS`.
- **Profil fotoğrafı / CV export (Sprint 5)**: fotoğraf CV volume'unun `photos/` alt dizininde (ayrı storage servisi yok), yalnızca JPEG/PNG ≤ 2 MB; Word CV Apache POI ile, AI çağrısı yok.
- **Backend testleri**: `.env` değişkenleri ortama alınmalı (JWT secret vb.), `OPENROUTER_API_KEY`/`OPENROUTER_MODEL` **boşaltılmalı** (gerçek AI çağrısı olmasın).
- **Arayüz dili**: İngilizce.
- **UI / Tasarım kimliği**: **"Sage & Sand"** — 2026-12-07'de kesinleşti (bkz. [`docs/DESIGN_SYSTEM.md`](docs/DESIGN_SYSTEM.md)). Koyu orman yeşili (#34483E) sidebar, kum beji (#F6F4ED) içerik arka planı, beyaz kartlar, sage green birincil aksiyon rengi. Merkezi token sistemi `frontend/src/index.css`'de tanımlıdır — **bileşenlerde ham hex/renk değeri kullanılmaz**, yalnızca token sınıfları (`bg-primary`, `text-foreground`, `bg-sidebar-accent` vb.). **Sprint 2 ve sonrasında geliştirilecek her modül bu tasarım sistemini kullanmak zorundadır**; yeni bir renk/stil ihtiyacı doğarsa önce `docs/DESIGN_SYSTEM.md` ve `index.css` güncellenir.
- **PDF**: PDFBox ile metin çıkarma; OCR kapsam dışı, okunamayan PDF için manuel giriş.
- **OpenRouter model seçimi**: Kullanıcı tarafından 2026-12-08'de `.env` üzerinden belirlendi (`OPENROUTER_MODEL` — değer kaynak kodda/dokümanlarda sabitlenmez, yalnızca ortam değişkeninde tutulur). Sprint 3A kapanışında kurgusal bir CV ile 3 gerçek API çağrısı yapılarak canlı doğrulandı: yapılandırılmış JSON (`response_format`/`structured_outputs`) desteği teyit edildi, toplam ~3272 token ve ~$0.003 maliyet ölçüldü (bkz. `docs/sprint-reports/sprint-03a.md` "Kapanış geçişi"). Token bütçesi için ek bir üst sınır kararı alınmadı; mevcut `OPENROUTER_MAX_INPUT_TOKENS`/`MAX_OUTPUT_TOKENS` (varsayılan 4000/2000) tek kullanıcılı ölçek için yeterli kabul edildi.
- **JVM varsayılan yerel ayarı**: Sprint 3E'de (2026-12-08) `CareerPilotBackendApplication`'a eklenen bir static initializer blokla `Locale.US`'e sabitlendi — önceden Sprint 3D kapanışında "tek bir özelliğin kapsamını aşan bir karar" olduğu için bilerek ertelenmişti (bkz. `docs/CHALLENGES.md`). Bu, Bean Validation'ın yerleşik mesajlarının (ör. `@NotEmpty`) JVM'in çalıştığı makineye göre Türkçeleşmesini önler; arayüz dili İngilizce olduğu için bu bir uygulama-geneli karardı.
- **AI model parametresi (`temperature`)**: Sprint 3E'de `OpenRouterProperties.temperature` (varsayılan **0.2**, `OPENROUTER_TEMPERATURE` ile override edilebilir) eklendi — tüm AI özellikleri için geçerlidir (merkezi `OpenRouterClientImpl`). Re-analysis tutarlılığını artırmak içindir; LLM çıktısının deterministik olduğunu garanti ETMEZ.

## Veri modeli kuralları

- Master CV ve Application CV birbirinden bağımsız `Resume` sürümleri olarak tutulur.
- `Resume` ↔ `Application` arasında gereksiz çift yönlü foreign key oluşturulmaz (tek yön: `Application.resume_id → Resume.id`).
- `Preparation` kayıtları ilgili ilana, analize ve kullanılan CV/profil sürümüne bağlanabilir.
- `Requirement` kayıtlarında ilan metni kaynak kanıtı (`source_evidence`) ile kullanıcı yetkinlik kanıtı (`user_evidence`) ayrı sütunlarda tutulur.
- İlk geri dönüş tarihi, mülakat tarihi, network takip tarihi ve öğrenme kaynakları veri modelinde ayrı alanlarla desteklenir.
- Kaydedilmiş (`SAVED`) ancak henüz başvurulmamış ilanlar gerçek başvuru istatistiklerine dahil edilmez (Insights hesaplamaları `Application.status != SAVED` filtresiyle çalışır — bir `JobPosting` kaydı tek başına "başvuru" sayılmaz).
- Entity ilişkileri, unique constraint, index, nullability ve silme davranışları (`ON DELETE` stratejisi) her migration'da açıkça tanımlanır.
- Tüm iş kuralları (puanlama, sayım, durum geçişleri, istatistik) backend'de deterministik olarak çalışır; AI sadece çıkarma/üretim yapar.

## Modül yapısı (backend, package-by-feature)

```
com.careerpilot.common    — config, exception handling, shared DTO/response wrapper
com.careerpilot.security  — Spring Security, JWT, tek kullanıcı auth
com.careerpilot.profile   — UserProfile, Resume, Skill, Project
com.careerpilot.job       — JobPosting, Application, StatusEvent
com.careerpilot.analysis  — JobAnalysis, Requirement, Preparation, scoring, CV Optimizer, Interview Prep, Bulk Job Analysis
com.careerpilot.network   — Contact, Category, Interaction, Referral
com.careerpilot.calendar  — CalendarEvent query-time aggregation
com.careerpilot.insights  — Application Insights dinamik hesaplama
com.careerpilot.roadmap   — Roadmap, RoadmapTask, AI Career Roadmap
com.careerpilot.ai        — OpenRouter client, prompt template, şema doğrulama, cache
```

Bağımlılık yönü tek taraflı: `analysis`/`roadmap`/`profile` → `ai`; `roadmap` → `analysis` (Bulk Job Analysis özetini ve `ProfileSnapshotBuilder`'ı yeniden kullanmak için, Sprint 3D); `calendar` → `job`/`network`/`roadmap`/`profile` (salt okunur; `profile` yalnızca öğrenme hedefi tarihleri için); `insights` (Application Insights + Dashboard) → `job`/`network`/`roadmap`/`profile`/`analysis` (salt okunur; Sprint 4'te kullanıcı tarafından onaylandı). `analysis` → `network` (salt okunur; Sprint 7, şirket adı eşleştirmesi için, ADR-0008). `calendar`/`insights` hiçbir modüle yazmaz ve AI kullanmaz. Döngüsel bağımlılık yok.

## Test altyapısı (backend)

İki meta-anotasyon vardır, amaca göre seçilir:

- **`@IntegrationTest`** (varsayılan, çoğu test): `@SpringBootTest` + `@AutoConfigureMockMvc` + `@ActiveProfiles("test")` + sınıf seviyesinde `@Transactional` (otomatik rollback). Hızlı ve izole, ama tüm test metodu TEK bir fiziksel transaction/Hibernate oturumu paylaştığı için bazı hata sınıflarını (readOnly ihlali, iç istisnanın rollback-only işaretlemesi, Set'in oturumlar arası sırası) **yapısal olarak hiç yakalayamaz** — gerçek üretimde her HTTP isteği kendi taze transaction'ını açar, bu anotasyon açmaz (bkz. `docs/CHALLENGES.md` #13/#25/#26/#27).
- **`@NonTransactionalIntegrationTest`** (Sprint 3E, transaction/oturum sınırı davranışının kendisi test edilecekse): aynı kurulum ama `@Transactional` YOK — her `mockMvc` çağrısı gerçek bir istekte olduğu gibi kendi transaction'ını/oturumunu açar. Rollback olmadığı için bu anotasyonu kullanan her test sınıfı kendi verisini `@AfterEach`'te elle temizlemelidir (`jobPostingRepository.deleteAll()` + `userProfileRepository.deleteAll()` — CASCADE ile tüm bağımlı tabloları temizler, bkz. V1 migration).

## Raporlama

Her sprint sonunda: değişen dosyalar, gerçek test sonuçları, karşılaşılan problemler ve alınan teknik kararlar `docs/sprint-reports/`, `docs/decisions/`, `docs/DEVELOPMENT_LOG.md` ve `docs/CHALLENGES.md` altında kayda geçirilir. Bu kayıtlar eğitim ödevi teslimi için kullanılacaktır — gerçek ve doğru olmalıdır.
