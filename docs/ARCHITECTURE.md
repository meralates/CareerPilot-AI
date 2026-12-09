# Mimari

## Genel bakış

```
┌──────────────────────┐        ┌───────────────────────────────┐        ┌──────────────┐
│  React + TS + Vite    │  HTTP  │  Spring Boot (modüler monolit)  │  JDBC  │  PostgreSQL   │
│  Tailwind + shadcn/ui │ ─────▶ │  package-by-feature              │ ─────▶ │  (Flyway ile  │
│  PWA (statik cache)   │  JWT   │  REST + OpenAPI                  │        │  versiyonlu)  │
└──────────────────────┘        └───────────────┬─────────────────┘        └──────────────┘
                                                  │
                                                  ▼
                                        ┌───────────────────┐
                                        │  OpenRouter API     │
                                        │  (ai modülü üzerinden)│
                                        └───────────────────┘
```

Frontend ile backend arasında kalıcı oturum yoktur: kimlik doğrulama stateless JWT (Bearer token) ile yapılır, CORS yalnızca frontend origin'ine açıktır.

## Backend: package-by-feature modülleri

```
com.careerpilot.common    — BaseEntity, ApiError, GlobalExceptionHandler, JacksonConfig, PagedResponse, OpenApiConfig, JPA auditing
com.careerpilot.security  — JWT auth, SecurityConfig, tek kullanıcılı login
com.careerpilot.profile   — UserProfile, Education, WorkExperience, Certificate, Resume (+PDF depolama/çıkarma), Skill, SkillResource, Project
com.careerpilot.job       — JobPosting, Application, StatusEvent
com.careerpilot.network   — Contact, Category, Interaction, Referral
com.careerpilot.analysis  — JobAnalysis, Requirement, Preparation (JobAnalysis/Requirement + TechnicalScoreCalculator Sprint 3B'de implemente edildi)
com.careerpilot.calendar  — CalendarEvent (yalnızca manuel; otomatik yansıma query-time) + CalendarService/Controller (Sprint 4B)
com.careerpilot.insights  — (entity yok) Application Insights (saf InsightsCalculator) + Dashboard (DashboardService), Sprint 4
com.careerpilot.roadmap   — Roadmap, RoadmapTask
com.careerpilot.ai        — OpenRouter client, prompt template, şema doğrulama (Sprint 3A'da implemente edildi)
```

### Modüller arası bağımlılık yönü

```
analysis ──▶ job, profile, ai
roadmap  ──▶ profile, ai
job      ──▶ profile (Resume), network (Contact)
calendar ──▶ job, network, roadmap, profile(skill)  (salt okunur, query-time)
insights ──▶ job, network, roadmap, profile, analysis (salt okunur; Dashboard için — Sprint 4 genişletmesi)
profile  ──▶ ai (PDF ayrıştırma, Sprint 3)
```

Hiçbir modül kendisine bağımlı olan bir modüle geri referans vermez (örn. `network`, `job`'u bilmez — bkz. [DATABASE.md](DATABASE.md) "Job ↔ Network döngüsel bağımlılığının önlenmesi").

### Katman sırası (her modül içinde)
`controller → service → repository (Spring Data JPA) → entity`. Sprint 2 itibarıyla `profile`, `job` ve `network` modüllerinin tam katmanı (controller/service/repository/DTO) mevcuttur — toplam 31 REST uç noktası (bkz. [API.md](API.md)). Sprint 3A'da `ai` modülü (OpenRouter client, prompt/şema) ve `profile` modülüne AI CV ayrıştırma + `Language` slice'ı eklendi. Sprint 3B'de `analysis` modülünün tam katmanı (`JobAnalysisService`/`JobAnalysisController` + saf `TechnicalScoreCalculator`) AI iş ilanı uyumluluk analizi (FR-04) için implemente edildi (bkz. aşağıdaki "AI modülü" bölümü). `calendar`, `insights`, `roadmap` hâlâ yalnızca entity/package-info seviyesindedir (Sprint 3C+).

## Sprint 4: Dashboard / Calendar / Insights
- **Kural tek yerde**: takip tarihi kuralı `network.FollowUpService`, "aktif roadmap" `roadmap.ActiveRoadmapProvider`, "bugün/saat dilimi" `common.TimeConfig` (`Clock`, Europe/Istanbul) içindedir; Calendar ve Dashboard aynı kuralı paylaşır, böylece iki ekran birbiriyle çelişmez.
- **Insights çekirdeği saf**: `InsightsCalculator` veritabanı/AI bilmez (`ApplicationFacts` girdisi); `ApplicationInsightsService` yalnızca iki sorgu çalıştırır (başvurular+ilan `JOIN FETCH`, durum geçmişleri `IN`) — N+1 yok.
- **Okuma servisleri `readOnly`**: yazma yapmazlar; profil yoksa oluşturmazlar (`ProfileService.getOrCreateProfile()` bilerek kullanılmaz — bkz. CHALLENGES #25).
- **Bağımlılık genişlemesi (CLAUDE.md'deki yönü genişletir)**: `insights → profile, analysis` (Dashboard'un kariyer hedefi, öğrenme hedefleri ve son analizler için salt okunur okuması) ve `calendar → profile(skill)`. Döngü yok. Onay için bkz. sprint-04.md "Kullanıcı onayı bekleyen kararlar".
- **Frontend**: `lib/istanbul.ts` tüm gün/saat dönüşümlerinin tek yeridir; grafik renkleri yalnızca `--color-chart-*` token'larından gelir.

## AI modülü (Sprint 3A)

- **`com.careerpilot.ai`**: `OpenRouterClient`/`OpenRouterClientImpl` (`RestClient` ile OpenAI-uyumlu `chat/completions` çağrısı; yapılandırılabilir zaman aşımı + sınırlı tekrar deneme + bellek içi hız sınırlayıcı), `prompt` paketi (`PromptTemplate`, `UntrustedContentWrapper` — prompt injection önleme, `CvParsingPromptV1`), `schema` paketi (`CvExtractionResult` + `CvExtractionValidator` — AI yanıtını doğrular, doğrulanmamış veri hiçbir zaman veritabanına yazılmaz), `PiiRedactor`, ayrı bir `AiExceptionHandler` (bkz. aşağıda). Model adı/API anahtarı boşken (`AiNotConfiguredException`) uygulamanın diğer tüm CRUD işlevleri etkilenmeden çalışır.
- **Hata yönetimi**: `AiExceptionHandler`, `common.GlobalExceptionHandler`'dan **kasıtlı olarak ayrı** bir `@RestControllerAdvice`'dır — `common`'ın `ai`'a bağımlı olmasına (modül bağımlılık yönünü tersine çevirecek bir ilişkiye) yol açmamak için. `common.ApiError` yeniden kullanılır.
- **CV ayrıştırma akışı** (`profile` modülü, `ai`'a bağımlı — zaten dokümante edilen `profile → ai` yönünde): `CvParsingService` bir `Resume`'un metnini AI'ya gönderir, sonucu `ResumeParseResult` olarak saklar (onay bekleme alanı — asla doğrudan profile yazılmaz), ve yalnızca kullanıcının onayladığı alt küme `apply()` ile mevcut `*Service.create()` metodlarıyla eklenir. Aynı resume/model/prompt için gereksiz AI çağrısını önleyen önbellek `ResumeParseResult.cacheKey` ile sağlanır (bkz. [DATABASE.md](DATABASE.md)).
- **İlan uyumluluk analizi akışı (Sprint 3B, FR-04)** (`analysis` modülü, `ai` + `profile` + `job`'a bağımlı — `analysis → ai/profile/job` yönünde): `JobAnalysisService`, `ProfileSnapshotBuilder` ile derlenen tek bir metin özetini (Master CV + Skill/WorkExperience/Education/Certificate/Language/Project) ilan metniyle birlikte `JobAnalysisPromptV1`'e gönderir; AI yalnızca gereksinimleri çıkarır ve her biri için nitel bir `matchStatus` üretir. **Ağırlıklandırma ve puan hesabı AI'de değil, tamamen backend'de** (`TechnicalScoreCalculator`, Spring'siz saf fonksiyon) deterministik olarak yapılır — bu, AI çıktısının doğrudan bir "uyumluluk puanı" olarak güvenilmediğini garanti eder. `ai` modülü `analysis`'ın enum'larına (`RequirementCategory` vb.) bağımlı olamayacağı için (`ai`→`analysis` yönü yasak), `JobRequirementExtractionValidator` (ai modülünde) enum alanlarını ham `String` olarak doğrular; güvenli enum dönüşümü (tanınmayan değerler için düşüş/fallback) `JobAnalysisService`'te yapılır.

**Transaction gotcha'sı**: tek-kullanıcılı profil deseni (`ProfileService.getOrCreateProfile()`) gerektiğinde satırı lazy olarak oluşturur (INSERT). Bu metodu doğrudan veya dolaylı çağıran hiçbir servis metodu `@Transactional(readOnly = true)` **olamaz** — aksi halde "cannot execute INSERT in a read-only transaction" hatası alınır (Spring'in `REQUIRED` propagation'ı iç çağrıyı dıştaki salt-okunur fiziksel transaction'a katar). Bu yüzden `profile` paketindeki tüm servis metodları salt `@Transactional`'dır.

**JPQL null-parametre gotcha'sı**: `WHERE (:search IS NULL OR LOWER(x) LIKE LOWER(CONCAT('%',:search,'%')))` deseninde `:search` null gönderildiğinde PostgreSQL JDBC sürücüsü parametre tipini çıkaramaz ve `function lower(bytea) does not exist` hatası verir. Çözüm: `CAST(:search AS string)` (bkz. `JobPostingRepository`, `ContactRepository`) — parametre tipini açıkça belirtir, null olsa bile.

## Kimlik doğrulama akışı

1. `POST /api/auth/login { username, password }` → `AuthenticationManager` (`DaoAuthenticationProvider` + `BCryptPasswordEncoder`) kimliği doğrular.
2. Başarılıysa `JwtService` HS256 ile imzalanmış bir JWT üretir (`APP_JWT_SECRET`, süre `APP_JWT_EXPIRATION_SECONDS`).
3. İstemci token'ı `Authorization: Bearer <token>` header'ıyla her istekte gönderir.
4. `JwtAuthenticationFilter` (her istekte, `UsernamePasswordAuthenticationFilter`'dan önce) token'ı doğrular ve `SecurityContextHolder`'a authentication nesnesi koyar.
5. Kullanıcı adı/şifre özeti **ortam değişkenlerinden** okunur (`APP_AUTH_USERNAME`, `APP_AUTH_PASSWORD_HASH`); kodda veya veritabanında hiçbir kimlik bilgisi yoktur. Registration, OAuth ve forgot-password kapsam dışıdır.

Açık endpoint'ler: `/api/auth/login`, `/actuator/health`, `/v3/api-docs/**`, `/swagger-ui/**`. Diğer her şey `authenticated()` gerektirir.

## Frontend mimarisi

- **Routing**: `react-router-dom` — `/login` herkese açık; kalan tüm rotalar `ProtectedRoute` ile korunur ve `AppLayout` (responsive sidebar/mobil nav) içinde render edilir.
- **Auth state**: `AuthContext` — token `localStorage`'da tutulur, `apiFetch` her istekte otomatik ekler, 401 durumunda token temizlenir.
- **Sayfa yapısı**: Dashboard, My Profile, Job Management, Network Hub, Career Development, Career Calendar, Application Insights, Settings (doküman bölüm 5 ile birebir).
- **PWA**: `vite-plugin-pwa`, `generateSW` modu, yalnızca derleme çıktısı statik dosyalar (`js,css,html,svg,png,ico,woff2`) precache edilir; `/api/**` service worker'a asla girmez.
- **Stil**: Tailwind CSS v4 (`@theme` ile merkezi token sistemi), responsive (mobile-first, `md:` breakpoint'te sidebar). Tasarım kimliği **"Sage & Sand"** — tam palet, erişilebilirlik (WCAG AA) kontrast tablosu ve bileşen kuralları: [`docs/DESIGN_SYSTEM.md`](DESIGN_SYSTEM.md).

## DevOps

- **Backend**: multi-stage Dockerfile (`eclipse-temurin:21-jdk` → `eclipse-temurin:21-jre`), Maven Wrapper ile bağımsız derleme.
- **Frontend**: multi-stage Dockerfile (`node:22-alpine` → `nginx:1.27-alpine`), SPA fallback routing nginx.conf ile.
- **PostgreSQL**: `postgres:16-alpine`, host portu **5433** (yerel Postgres.app 5432 kullandığı için).
- **Docker network**: özel subnet (`10.89.42.0/24`) tanımlanmıştır — bu makinede diğer projelerin ağları Docker'ın varsayılan adres havuzunu doldurduğu için (bkz. `docs/decisions/0003-docker-network-subnet.md`).
- **Sırlar**: `.env` (gitignore'da) → `docker-compose.yml` ortam değişkenleri → Spring `application.yml` placeholder'ları. Hiçbir sır kaynak kodda veya migration'da yoktur.
- **CV dosya depolama**: yüklenen PDF'ler UUID tabanlı fiziksel dosya adlarıyla, adlandırılmış bir Docker volume'da (`careerpilot_resume_storage` → `/data/resumes`) kalıcı olarak saklanır (container yeniden oluşturulsa da korunur). Dosyalara yalnızca kimlik doğrulamalı `GET /api/resumes/{id}/file` üzerinden erişilir — hiçbir zaman statik/public bir yoldan servis edilmez. `ResumeStorageService.resolveSafely()` path-traversal'a karşı dosya yolunu `rootDirectory` ile sınırlar.

## Çalıştırma

```bash
# 1) Ortam değişkenlerini hazırla
cp .env.example .env   # ve APP_AUTH_PASSWORD_HASH / APP_JWT_SECRET değerlerini doldur

# 2) Tüm sistemi ayağa kaldır
docker compose up -d --build

# 3) Kontrol
curl http://localhost:8080/actuator/health
open http://localhost:5173
```

Yerel geliştirme için backend'i Docker dışında JDK 21 ile çalıştırma komutları [README.md](../README.md) içindedir.

## Sprint 5 eklemeleri
- `profile` modülü: `ProfilePhotoService` (UUID adlı dosya, imza doğrulama, yetkili endpoint), `ProfileSummaryGenerator` (deterministik özet), `CvExportService` (Apache POI, tek sütun ATS dostu .docx). `profile` → hiçbir yeni modüle bağımlı değildir.
- Frontend: kök ve rota bazlı `ErrorBoundary` (beyaz ekranı önler), 401 olayı `AuthProvider`'a yayılır. nginx: `/assets/` eksikse 404, `sw.js`/`index.html` no-cache.
- Bağımlılık yönü değişmedi; çok kullanıcılı sahiplik katmanı ADR-0006'da önerildi (uygulanmadı).

## Kimlik ve sahiplik (ADR-0006)
`security` modülü `AppUser`, `AuthController`, `JwtAuthenticationFilter` ve `SecurityCurrentUser`'ı barındırır; diğer modüller yalnızca `common.CurrentUser` arayüzüne bağlıdır (bağımlılık yönü korunur). Kök kayıtlar `owner_id`/`user_id` taşır; alt kayıtlar sahipliği ebeveynden alır ve servisler her sorguda sahiplik filtresi uygular.

## Sprint 6 eklemeleri
`roadmap`: `RoadmapService` (üretim/yeniden üretim), `RoadmapManagementService` (CRUD/geçmiş), `RoadmapMapper`; `job`: `imports` (toplu içe aktarma) ve `discovery` (sağlayıcı arayüzü + Arbeitnow); `analysis`: `SmartJobImportService`, `MarketSkillGapService`, `RejectionAnalysisService`, `CareerReportService`, `AnalysisHistoryService`. Bağımlılık yönü değişmedi (insights AI'sız/salt okunur). Frontend: `features/roadmap`, `features/job/imports`, `features/insights/{MarketSkillGapTab,RejectionAnalysisTab}`, `pages/CareerReportsPage`.
