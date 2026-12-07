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
com.careerpilot.common    — BaseEntity, ApiError, GlobalExceptionHandler, OpenApiConfig, JPA auditing
com.careerpilot.security  — JWT auth, SecurityConfig, tek kullanıcılı login
com.careerpilot.profile   — UserProfile, Resume, Skill, SkillResource, Project
com.careerpilot.job       — JobPosting, Application, StatusEvent
com.careerpilot.network   — Contact, Category, Interaction, Referral
com.careerpilot.analysis  — JobAnalysis, Requirement, Preparation
com.careerpilot.calendar  — CalendarEvent (yalnızca manuel; otomatik yansıma query-time)
com.careerpilot.insights  — (entity yok — Application Insights dinamik hesaplanır)
com.careerpilot.roadmap   — Roadmap, RoadmapTask
com.careerpilot.ai        — (Sprint 3) OpenRouter client, prompt template, şema doğrulama, cache
```

### Modüller arası bağımlılık yönü

```
analysis ──▶ job, profile, ai
roadmap  ──▶ profile, ai
job      ──▶ profile (Resume), network (Contact)
calendar ──▶ job, network, roadmap   (salt okunur, query-time)
insights ──▶ job                     (salt okunur, query-time)
profile  ──▶ ai (PDF ayrıştırma, Sprint 3)
```

Hiçbir modül kendisine bağımlı olan bir modüle geri referans vermez (örn. `network`, `job`'u bilmez — bkz. [DATABASE.md](DATABASE.md) "Job ↔ Network döngüsel bağımlılığının önlenmesi").

### Katman sırası (her modül içinde)
`controller → service → repository (Spring Data JPA) → entity`. Sprint 1 kapsamında yalnızca `security` modülünün tam katmanı (controller/service/filter) mevcuttur; diğer modüllerde yalnızca entity + Flyway şeması vardır (Hibernate `ddl-auto: validate` ile doğrulanmıştır) — repository/service/controller katmanları Sprint 2'de eklenecektir.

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
