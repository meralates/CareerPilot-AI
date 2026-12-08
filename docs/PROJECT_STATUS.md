# Proje Durumu (son güncelleme: 2026-12-08)

Bu dosya, bir sonraki Claude oturumunun kaldığımız yerden hızlıca devam edebilmesi için tutulur. Ayrıntılar için `docs/sprint-reports/`, `docs/DEVELOPMENT_LOG.md`, `docs/CHALLENGES.md`, `CLAUDE.md`'ye bakın — bu yalnızca bir özet/indeks.

## Nerede kaldık

**Sprint 3B (AI Job Compatibility Analysis / FR-04) tamamlandı ve kapanış geçişinde gerçek bir OpenRouter API çağrısıyla uçtan uca doğrulandı** (bkz. `docs/sprint-reports/sprint-03b.md` "Kapanış geçişi"). Sprint 3B commit'i (`feat: implement AI job compatibility analysis and deterministic scoring`) kullanıcı onayıyla oluşturuldu. **Push/deployment yapılmadı, Sprint 3C'ye başlanmadı** — kullanıcı onayı bekliyor.

## Tamamlanan özellikler

- **Sprint 1**: Spring Boot 4.0.10/Java 21 backend, React/TS/Vite frontend, PostgreSQL+Flyway, JWT auth (tek kullanıcı), Docker Compose, "Sage & Sand" tasarım sistemi (`docs/DESIGN_SYSTEM.md`).
- **Sprint 2A — Personal Workspace**: Profil, Education/WorkExperience/Certificate CRUD, Master CV ve Application CV'nin bağımsız versiyonlanması (PDFBox metin çıkarma + manuel giriş fallback'i), Developer Portfolio (proje↔yetkinlik çoka-çok), Skill/Learning Tracker.
- **Sprint 2B — Job & Application**: İş ilanı CRUD+arama, 7 sabit durumlu (serbest sıralı) başvuru takibi, tarihli durum geçmişi, `firstResponseAt`/`interviewDates` türetimi.
- **Sprint 2C — Network Hub**: Kişi/kategori/etkileşim/referans CRUD, aynı-şirket↔iş ilanı çapraz bağlantısı, kişi↔başvuru referans bağlantısı, **Edit Application** (CV/referans/kaynak/tarih/not sonradan düzenlenebilir, durum yalnızca ayrı PATCH ile değişir).
- **Sprint 3A — AI Infrastructure & CV Parsing**: `com.careerpilot.ai` modülü (OpenRouter client, prompt template, şema doğrulama, hız sınırlama/tekrar deneme/zaman aşımı, PII redaksiyonu), AI destekli CV ayrıştırma — önizleme/onay ekranı üzerinden, yalnızca onaylanan bilgiler profile aktarılıyor. `Language` modülü (CRUD). Gerçek bir OpenRouter API çağrısıyla uçtan uca doğrulandı.
- **Sprint 3B — AI Job Compatibility Analysis (FR-04)**: `com.careerpilot.analysis` modülü ilk kez implemente edildi — ilan metninden gereksinim çıkarma (6 kategori: Skill/Experience/Education/Language/Certification/Soft Skill) + profil eşleştirme tek bir AI çağrısında; **Technical Match Score backend'de deterministik hesaplanır** (`TechnicalScoreCalculator`, AI'den bağımsız), zorunlu deneyim/eğitim/dil ayrı "eligibility" olarak gösterilir, `UNVERIFIED` gereksinimler puana karışmaz, Coverage Rate raporlanır. Cache + outdated işaretleme (geçmiş analiz silinmez, yalnızca `outdated` işaretlenir) + force re-analysis. Job Detail sayfasına "AI Job Analysis" bölümü eklendi. **Kapanış geçişinde 3 gerçek, ücretli OpenRouter çağrısıyla canlı doğrulandı** — kaynak kanıt uydurmadan gereksinim çıkarma, bağımsız elle hesaplanan puan/coverage'ın backend sonucuyla birebir eşleşmesi, cache/force/outdated mekanizmalarının hepsi, ve frontend'de gerçek sonucun doğru render edilmesi (bkz. `docs/sprint-reports/sprint-03b.md` "Kapanış geçişi").
- **36 REST uç noktası** (34 + 2 yeni: `POST`/`GET /api/jobs/{jobId}/analysis`), tam liste: `docs/API.md` veya canlı `http://localhost:8080/v3/api-docs`.

## Mevcut teknik durum

- **Backend testleri**: 69/69 geçiyor (`cd backend && set -a && source ../.env && set +a && JAVA_HOME=$(/usr/libexec/java_home -v 21) ./mvnw test` — düz `source ../.env` yeterli değil, bkz. CHALLENGES.md #17). Sprint 3B'de +16 yeni test (`TechnicalScoreCalculatorTest` 8, `JobAnalysisModuleTest` 8) — canlı doğrulama sonrası yeniden çalıştırıldı, değişiklik yok.
- **Frontend testleri**: 13/13 geçiyor (+4 yeni — `JobAnalysisSection.test.tsx`), `npm run build` başarılı (tip kontrolü dahil).
- **Docker**: `docker compose ps` → 3/3 ayakta (postgres healthy, backend+frontend Sprint 3B kodunu içeren imajlarla çalışıyor). İlk build denemesinde Docker Desktop'ın buildkit builder'ında bozuk bir "lease" hatası ~1 saat sessizce askıda kaldı (imaj güncellenmedi) — yalnızca bu projenin build cache'i temizlenerek düzeltildi (bkz. CHALLENGES.md #22).
- **Veritabanı**: V1 (Sprint 1) + V2 (Sprint 2) + V3 (Sprint 3A) + **V4 (`V4__job_analysis_scoring.sql`, Sprint 3B — `job_analysis`'a status/outdated/eligibility sütunları, `requirement`'a name/minimum_level + 2 yeni kategori)**. V1/V2/V3 **hiç değiştirilmedi**. Gerçek Docker veritabanında da uygulandı ve canlı test edildi.
- **AI yapılandırması**: `OPENROUTER_API_KEY`/`OPENROUTER_MODEL` (`google/gemini-3.1-flash-lite`) — hem CV ayrıştırma (Sprint 3A) hem Job Analysis (Sprint 3B, FR-04) için **gerçek API çağrılarıyla canlı doğrulandı**. Sprint 3B kapanışında kurgusal bir CV+profil+ilanla 3 gerçek API çağrısı yapıldı (hiç retry gerekmedi): toplam 5574 token (3314 girdi + 2260 çıktı), tahmini maliyet ≈ $0.0042. Bağımsız elle hesaplanan Technical Match Score/Coverage Rate, backend'in döndürdüğü değerlerle **birebir eşleşti** (iki farklı çağrıda da, %60.0/%100.0 ve %71.43/%100.0) — bkz. `docs/sprint-reports/sprint-03b.md`.
- **Gerçek veri**: Tek kullanıcı profili (ad/hedef pozisyon), 1 manuel-giriş Master CV, 1 "Spring Boot" yetkinlik kaydı, 1 "CareerPilot AI" proje kaydı — korunuyor, Sprint 3B kapanış geçişinde de **hiç değişmedi** (baseline ile satır satır diff'lenerek doğrulandı). İş ilanı/başvuru/network kişisi/language/job_analysis tabloları hâlâ **boş** (kapanış geçişinde oluşturulan tüm kurgusal test verisi — 1 iş ilanı, 1 Master CV, 1 yetkinlik — temizlendi).

## Bilinen gap'ler / Sprint 3C'ye devreden açık noktalar

- CV Optimizer (FR-09), Interview Preparation (FR-10), toplu/batch ilan analizi, roadmap/calendar/insights entegrasyonu henüz yok — Sprint 3B kapsamı yalnızca FR-04'tü.
- Token bütçesi için ayrı bir üst sınır kararı alınmadı; mevcut varsayılan `OPENROUTER_MAX_INPUT_TOKENS`/`MAX_OUTPUT_TOKENS` (4000/2000) tek kullanıcılı ölçek için yeterli kabul edildi.
- Kapanış geçişinde modelin iki ayrı çağrısında gereksinim sayısı/ayrımı biraz farklılaştı (ör. "Java" bazen ayrı bir SKILL, bazen yalnızca EXPERIENCE açıklamasının bir parçası olarak çıkarıldı) — bu, gerçek bir LLM'in beklenen doğal değişkenliği, bir hata değil; backend puanlaması her iki durumda da doğru şekilde deterministik kaldı.

## Önemli hatırlatmalar

- Kullanıcının gerçek şifresi hiçbir zaman bilinmez/istenmez — canlı backend testleri için `APP_JWT_SECRET` ile yerel olarak üretilen bir test JWT'si kullanılır (`sub: "admin"`, bkz. `.env`'deki `APP_AUTH_USERNAME`).
- Commit/push/deployment için her zaman açık kullanıcı onayı gerekir.
- Sage & Sand tasarım sistemi tüm yeni modüllerde korunmalı — ham hex/renk değeri yok, yalnızca `index.css` token'ları (`Badge`'in `success`/`warning`/`destructive`/`outline` varyantları `MET`/`PARTIAL`/`MISSING`/`UNVERIFIED` için kullanılıyor).
- Flyway migration'ları asla değiştirilmez, yalnızca yeni `V{n}__...sql` eklenir.
- `job_analysis.cache_key` artık (V4'ten itibaren) `resume_parse_result` ile aynı desende **kısmi** unique index (`WHERE status='SUCCESS'`) — tam `UNIQUE` constraint'e **geri dönülmemeli** (Sprint 3A'daki CHALLENGES.md #19 hatasını tekrar eder); Sprint 3B kapanışında bu desenin force re-analysis'te hiçbir hataya yol açmadığı canlı olarak doğrulandı.
- `docker buildx prune`/`docker system prune` gibi komutlar **asla global olarak** çalıştırılmamalı — bu makinede CareerPilot-AI dışında başka projelere ait onlarca konteyner/build cache'i var; yalnızca bu projenin ilgili build cache'i hedeflenmeli.
