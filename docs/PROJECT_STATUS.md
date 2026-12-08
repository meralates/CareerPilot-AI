# Proje Durumu (son güncelleme: 2026-12-08)

Bu dosya, bir sonraki Claude oturumunun kaldığımız yerden hızlıca devam edebilmesi için tutulur. Ayrıntılar için `docs/sprint-reports/`, `docs/DEVELOPMENT_LOG.md`, `docs/CHALLENGES.md`, `CLAUDE.md`'ye bakın — bu yalnızca bir özet/indeks.

## Nerede kaldık

**Sprint 3A (AI Infrastructure & CV Parsing) tamamlandı ve kapanış geçişinde gerçek bir OpenRouter API çağrısıyla uçtan uca doğrulandı** (bkz. `docs/sprint-reports/sprint-03a.md` "Kapanış geçişi"). Sprint 2 (`feat: complete sprint 2 core career management features`) yerel olarak commit edilmiş durumda; Sprint 3A commit'i bu geçişin onayından sonra oluşturulacak. **Push/deployment yapılmadı, Sprint 3B'ye başlanmadı** — kullanıcı onayı bekliyor.

## Tamamlanan özellikler

- **Sprint 1**: Spring Boot 4.0.10/Java 21 backend, React/TS/Vite frontend, PostgreSQL+Flyway, JWT auth (tek kullanıcı), Docker Compose, "Sage & Sand" tasarım sistemi (`docs/DESIGN_SYSTEM.md`).
- **Sprint 2A — Personal Workspace**: Profil, Education/WorkExperience/Certificate CRUD, Master CV ve Application CV'nin bağımsız versiyonlanması (PDFBox metin çıkarma + manuel giriş fallback'i), Developer Portfolio (proje↔yetkinlik çoka-çok), Skill/Learning Tracker.
- **Sprint 2B — Job & Application**: İş ilanı CRUD+arama, 7 sabit durumlu (serbest sıralı) başvuru takibi, tarihli durum geçmişi, `firstResponseAt`/`interviewDates` türetimi.
- **Sprint 2C — Network Hub**: Kişi/kategori/etkileşim/referans CRUD, aynı-şirket↔iş ilanı çapraz bağlantısı, kişi↔başvuru referans bağlantısı, **Edit Application** (CV/referans/kaynak/tarih/not sonradan düzenlenebilir, durum yalnızca ayrı PATCH ile değişir).
- **Sprint 3A — AI Infrastructure & CV Parsing**: `com.careerpilot.ai` modülü (OpenRouter client, prompt template, şema doğrulama, hız sınırlama/tekrar deneme/zaman aşımı, PII redaksiyonu), AI destekli CV ayrıştırma (`Education`/`WorkExperience`/`Internships`/`TechnicalSkills`/`Projects`/`Certifications`/`Languages`) — önizleme/onay ekranı üzerinden, yalnızca onaylanan bilgiler profile aktarılıyor. Yeni `Language` modülü (CRUD).
- **34 REST uç noktası** (31 + 3 yeni: Languages CRUD + CV parse/apply), tam liste: `docs/API.md` veya canlı `http://localhost:8080/v3/api-docs`.

## Mevcut teknik durum

- **Backend testleri**: 53/53 geçiyor (`cd backend && set -a && source ../.env && set +a && JAVA_HOME=$(/usr/libexec/java_home -v 21) ./mvnw test` — düz `source ../.env` yeterli değil, bkz. CHALLENGES.md #17). +1 regresyon testi (kapanış geçişinde bulunan gerçek bir hata için, bkz. CHALLENGES.md #19).
- **Frontend testleri**: 9/9 geçiyor, `npm run build` başarılı (tip kontrolü dahil).
- **Docker**: `docker compose ps` → 3/3 healthy (postgres/backend/frontend), kapanış geçişindeki düzeltmeyle yeniden build edildi.
- **Veritabanı**: V1 (Sprint 1) + V2 (Sprint 2) + **V3 (`V3__cv_ai_parsing.sql`, Sprint 3A — `language` ve `resume_parse_result` tabloları)**. V1/V2 **hiç değiştirilmedi**.
- **CV depolama**: Adlandırılmış Docker volume (`careerpilot_resume_storage` → `/data/resumes`), yalnızca kimlik doğrulamalı `GET /api/resumes/{id}/file` ile erişilir. `backend/Dockerfile`'da volume izin düzeltmesi var (bkz. CHALLENGES.md #15) — bu olmadan root-olmayan container kullanıcısı dosya yazamaz.
- **AI yapılandırması**: `OPENROUTER_API_KEY`/`OPENROUTER_MODEL` kullanıcı tarafından 2026-12-08'de dolduruldu (`google/gemini-3.1-flash-lite`) ve **gerçek bir CV ile canlı olarak doğrulandı** — yapılandırılmış JSON desteği, cache (hit + force-bypass), onay/apply akışı, 3 gerçek API çağrısı (~3272 token, ~$0.003) — bkz. `docs/sprint-reports/sprint-03a.md` "Kapanış geçişi". `docker-compose.yml`'de eksik olan 5 `OPENROUTER_*` env aktarımı da bu geçişte düzeltildi (bkz. CHALLENGES.md #19).
- **Gerçek veri**: Tek kullanıcı profili (ad/hedef pozisyon), 1 manuel-giriş Master CV, 1 "Spring Boot" yetkinlik kaydı, 1 "CareerPilot AI" proje kaydı — korunuyor, değişmedi. Kapanış geçişinde test için oluşturulan kurgusal CV ve ondan türetilen tüm kayıtlar (education/work-experience/certificate/skill/project/language) API üzerinden temizlendi — iş ilanı/başvuru/network kişisi/language tabloları şu an **boş**.

## Bilinen gap'ler / Sprint 3B'ye devreden açık noktalar

- `analysis`, `calendar`, `insights`, `roadmap` modülleri yalnızca entity/package-info seviyesinde (Sprint 3B kapsamı — iş ilanı AI analizi, CV optimizer, interview prep, roadmap).
- İş ilanı metninden AI ile analiz/eşleştirme (Requirement/Preparation) henüz yok — Sprint 3A kapsamı yalnızca CV ayrıştırmaydı.
- Token bütçesi için ayrı bir üst sınır kararı alınmadı; mevcut varsayılan `OPENROUTER_MAX_INPUT_TOKENS`/`MAX_OUTPUT_TOKENS` (4000/2000) tek kullanıcılı ölçek için yeterli kabul edildi.

## Sprint 3B hazırlık durumu

OpenRouter model seçimi artık netleşti ve canlı doğrulandı (yukarıya bakın) — Sprint 3B için bu açık karar kapandı. Veri modeli (`JobAnalysis`, `Requirement`, `Preparation`, `Roadmap`, `RoadmapTask` entity'leri) Sprint 1'den beri hazır; AI altyapısı (Sprint 3A) artık kullanılabilir ve doğrulanmış durumda — yalnızca `analysis`/`roadmap` repository/service/controller katmanları eksik.

## Önemli hatırlatmalar

- Kullanıcının gerçek şifresi hiçbir zaman bilinmez/istenmez — canlı backend testleri için `APP_JWT_SECRET` ile yerel olarak üretilen bir test JWT'si kullanılır (`sub: "admin"`, bkz. `.env`'deki `APP_AUTH_USERNAME`).
- Commit/push/deployment için her zaman açık kullanıcı onayı gerekir.
- Sage & Sand tasarım sistemi tüm yeni modüllerde korunmalı — ham hex/renk değeri yok, yalnızca `index.css` token'ları.
- Flyway migration'ları asla değiştirilmez, yalnızca yeni `V{n}__...sql` eklenir.
