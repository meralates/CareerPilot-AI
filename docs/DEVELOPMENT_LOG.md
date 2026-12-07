# Geliştirme Günlüğü

## 2026-12-07 — Sprint 1: Infrastructure & Foundation

### Ortam
- Proje klasörü `~/Projects/CareerPilot-AI` olarak oluşturuldu, git repository başlatıldı (henüz commit yapılmadı — kullanıcı onayı bekleniyor).
- JDK 21 (`openjdk@21`, 21.0.13.1) Homebrew ile keg-only kuruldu; sistem varsayılanı JDK 24 olarak korundu.
- PostgreSQL, Docker Compose üzerinden `postgres:16-alpine` ile host portu **5433**'te ayağa kaldırıldı (yerel Postgres.app 5432 kullandığı için).

### Backend
- Spring Initializr'dan **Spring Boot 4.0.10.RELEASE**, Java 21, Maven + Maven Wrapper ile proje iskeleti üretildi (bkz. `docs/decisions/0001-jdk-and-spring-boot-version.md` — bu tarihte start.spring.io yalnızca Boot ≥4.0.0 üretebiliyor).
- Bağımlılıklar: `spring-boot-starter-webmvc`, `-data-jpa`, `-security`, `-validation`, `-actuator`, `flyway-database-postgresql`, `springdoc-openapi-starter-webmvc-ui` (2.8.6), `jjwt-api/-impl/-jackson` (0.12.6), `org.apache.pdfbox:pdfbox` (3.0.7).
- Package-by-feature modül yapısı kuruldu: `common`, `security`, `profile`, `job`, `network`, `analysis`, `calendar`, `insights`, `roadmap`, `ai`.
- 20 JPA entity yazıldı (tüm veri modeli — bkz. `docs/DATABASE.md`), Flyway `V1__init_schema.sql` ile tam şema oluşturuldu.
- `Hibernate ddl-auto: validate` ile entity ↔ şema tutarlılığı doğrulandı (ilk denemede, bir compile hatası dışında hatasız geçti).
- Spring Security: tek kullanıcılı JWT authentication (`SecurityConfig`, `JwtService`, `JwtAuthenticationFilter`, `AuthController`, `SecurityUserConfig`, `PasswordHashGeneratorRunner`).
- `GlobalExceptionHandler`: validation, 404 (`NoResourceFoundException`), generic 500 — bkz. CHALLENGES.md için düzeltilen bir hata.
- OpenAPI/Swagger UI yapılandırıldı (`OpenApiConfig`, Bearer şeması).
- Testler: `AuthControllerTest` (4 senaryo) + `CareerPilotBackendApplicationTests` (context yükleme) — **5/5 geçti**.
- Dockerfile (multi-stage, `eclipse-temurin:21-jdk` → `-jre`).

### Frontend
- Vite + React 19 + TypeScript 7 (`npm create vite@latest -- --template react-ts`).
- Tailwind CSS v4 (`@tailwindcss/vite`), marka renk paleti ilan dokümanındaki lacivert (#27466C) baz alınarak tanımlandı.
- `react-router-dom` ile routing, `AuthContext` + `ProtectedRoute` ile JWT tabanlı koruma.
- Responsive `AppLayout`: masaüstünde sabit sidebar, mobilde hamburger + slide-over nav.
- 8 sayfa iskeleti: Dashboard (temel stat kartları), My Profile, Job Management, Network Hub, Career Development, Career Calendar, Application Insights, Settings.
- `vite-plugin-pwa`: yalnızca statik derleme çıktısı cache'lenir, `/api/**` service worker'a hiç girmez.
- Vitest + React Testing Library: 2 smoke testi (`App.test.tsx`) — **2/2 geçti**.
- Dockerfile (multi-stage, `node:22-alpine` → `nginx:1.27-alpine`, SPA fallback routing).

### Doğrulama
- Backend tek başına (`./mvnw spring-boot:run`, JDK 21 ile): health-check, login (doğru/yanlış şifre), JWT korumalı endpoint (tokensız/geçersiz/geçerli), OpenAPI docs — hepsi tarayıcı dışı `curl` ile manuel doğrulandı.
- Frontend, yerleşik tarayıcı (Claude Browser pane) ile görsel olarak doğrulandı: login ekranı, başarılı giriş → dashboard, sidebar navigasyonu, mobil (375×812) hamburger menü.
- `docker compose up -d --build`: PostgreSQL + backend + frontend üç konteyner de health/200 ile ayağa kalktı; container-to-container bağlantı (`postgres:5432`) ve login akışı Docker üzerinden de doğrulandı.

### Kapanış öncesi güvenlik kontrolü (aynı gün, ikinci geçiş)
Kullanıcı talebiyle Sprint 1 kapanmadan önce ek bir kalite/güvenlik kontrolü yapıldı: Docker port eşlemeleri `127.0.0.1`'e sabitlendi (önceden `0.0.0.0`'a açıktı), CORS `allowCredentials` gereksiz olduğu için kapatıldı, `GlobalExceptionHandler`'a eksik olan hata loglaması eklendi, üretilen PWA service worker dosyası (`dist/sw.js`) incelenerek API yanıtlarının hiçbir şekilde cache'lenmediği doğrulandı, ve tüm testler + Docker Compose yeniden çalıştırılıp doğrulandı. Tam bulgu tablosu: `docs/sprint-reports/sprint-01.md`.

### Kullanıcı testi öncesi ek düzeltmeler (aynı gün, üçüncü geçiş)
Kullanıcı kendi testine başlamadan önce iki ek talep geldi: (1) eksik/geçersiz JWT için 401, yetki yetersizliği için 403 döndürülmesi — `JwtAuthenticationEntryPoint`/`JwtAccessDeniedHandler` eklendi, `SecurityConfig` ve ilgili testler güncellendi (7/7 geçti); (2) şifre belirlemenin shell geçmişine düz metin yazmayan bir yöntemle yapılması — eski `PasswordHashGeneratorRunner` (CLI argümanı tabanlı) kaldırılıp yerine `backend/scripts/set-password.sh` (gizli `read -s` istemi + stdin pipe) ve bağımsız `GeneratePasswordHash` aracı eklendi. Detaylar: `docs/decisions/0003-...`, `docs/sprint-reports/sprint-01.md`.

### Tasarım kimliği revizyonu: "Sage & Sand" (aynı gün, dördüncü geçiş)
Kullanıcı önceki mavi/lavanta paletini reddedip kesinleşmiş bir tasarım kimliği (Sage & Sand) verdi — 10 renk, tipografi (Inter), ikon (Lucide), köşe yuvarlaklığı (10–12px) ve erişilebilirlik (WCAG AA) gereksinimleriyle. Yapılanlar:
- `frontend/src/index.css`: tüm eski token'lar (`brand-*`, `ink`, `surface`) kaldırıldı; shadcn/ui konvansiyonuyla uyumlu yeni merkezi token seti (`background`, `foreground`, `card`, `primary`, `secondary`, `accent`, `muted`, `destructive`, `success`, `warning`, `border`, `ring`, `sidebar-*`) tanımlandı.
- Palet, WCAG AA kontrast formülüyle Python'da hesaplanarak doğrulandı (bkz. `docs/DESIGN_SYSTEM.md`). Kritik bulgu: **Sage Green (#718C78) ham haliyle koyu sidebar zemininde metin olarak AA'yı geçemiyor (2.67:1)** — bunun yerine Sand'ın %65 opaklıkla karışımı (`#A8AFA7`, 4.84:1) pasif menü metni için ayrı bir token olarak tanımlandı.
- `@fontsource/inter` self-hosted olarak eklendi; yalnızca latin+latin-ext alt kümeleri (cyrillic/greek hariç) — PWA precache boyutu 34 dosyadan 14'e, 711KB'den 561KB'a indi.
- `src/lib/utils.ts` (`cn()`) ve `src/components/ui/button.tsx` (shadcn/ui kalıbında, `cva` tabanlı) eklendi — ilk gerçek shadcn/ui-uyumlu bileşen.
- `AppLayout`, `LoginPage`, `PlaceholderPage`, `DashboardPage` yeni token'larla yeniden stillendirildi; routing/auth mantığı değişmedi. Mobil slide-over nav artık masaüstü sidebar ile aynı koyu zemini kullanıyor (önceden beyazdı, tutarsızdı).
- Doğrulama: frontend testleri 2/2, build başarılı, masaüstü+mobil (375×812) görsel kontrol tarayıcıda yapıldı, Docker frontend servisi yeniden build edilip gerçek dağıtımda da doğrulandı.
- `docs/DESIGN_SYSTEM.md` oluşturuldu (tam palet tablosu, kontrast hesapları, bileşen kuralları); `CLAUDE.md` ve `docs/ARCHITECTURE.md` referans eklenerek güncellendi.

### Kapsam dışı bırakılanlar (bilinçli, Sprint 2/3'e ertelendi)
- Profile/Job/Network/Analysis/Roadmap modüllerinin repository/service/controller katmanları (yalnızca entity + şema hazır).
- AI (`ai` modülü) implementasyonu — OpenRouter client, prompt template, cache.
- PDF metin çıkarma (PDFBox bağımlılığı eklendi, kullanım kodu yok).
