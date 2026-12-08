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

## 2026-12-07/08 — Sprint 2: Core Features (Personal Workspace, Job & Application, Network Hub)

### Sprint 1 yerel commit
Sprint 2'ye başlamadan önce Sprint 1 kapsamı (altyapı, güvenlik sertleştirmeleri, Sage & Sand tasarım sistemi) tek bir yerel commit olarak kaydedildi: `feat: complete sprint 1 infrastructure and design system` (push/deploy yapılmadı — kullanıcı onayı bekleniyor).

### Backend
- Flyway `V2__profile_details_and_resume_storage.sql` (V1 hiç değiştirilmedi — bkz. `docs/DATABASE.md`): `education`, `work_experience`, `certificate` tabloları; `skill`/`project`/`resume`/`job_posting` üzerinde yeni sütun ve constraint'ler; 5 varsayılan network kategorisi seed.
- `profile`, `job`, `network` modüllerinin tam DTO/Service/Repository/Controller katmanları yazıldı — toplam **31 REST uç noktası** (bkz. `docs/API.md`).
- CV yönetimi: PDFBox ile metin çıkarma (`ResumeTextExtractor`, okunamayan PDF'ler manuel giriş'e düşer), UUID tabanlı kalıcı dosya depolama (`ResumeStorageService`, path-traversal korumalı), Master/Application CV bağımsız versiyonlama.
- İş/başvuru takibi: 7 sabit durum (`SAVED…WITHDRAWN`), serbest sıralı geçiş, her değişiklikte otomatik `StatusEvent`; `firstResponseAt`/`interviewDates` ayrı sütun olarak tutulmaz, `StatusEvent` geçmişinden türetilir.
- Network Hub: 5 varsayılan + kullanıcı tanımlı kategoriler (çoka-çok), kişi↔iş ilanı çapraz bağlantısı (`JobPostingContactsService.findContactsAtSameCompany`), `job`→`network` tek yönlü bağımlılık (döngüsel bağımlılık yok — `Referral` entity'sinde `applicationId` kasıtlı olarak yok).
- Testler: `ProfileModuleTest` (12), `JobModuleTest` (5), `JobNetworkCrossLinkTest` (1), `NetworkModuleTest` (6) + mevcut `AuthControllerTest` (6) + `CareerPilotBackendApplicationTests` (1) — **31/31 geçti**.

### Frontend
- Genel altyapı: `createCrudApi<T>()` fabrika fonksiyonu, `useAsyncList()` hook'u, `ToastProvider`, yeni shadcn/ui bileşenleri (`dialog`, `select`, `tabs`, `confirm-dialog`, `badge`, `empty-state`, `spinner`) — tamamı Sage & Sand token setiyle, hardcoded renk yok.
- 6 sekmeli Profil sayfası (Overview/Education/Experience/Certificates/Portfolio/Resumes), Career Development (yetkinlik+öğrenme takibi), Job Management + iş ilanı detay sayfası (aynı şirket kişileri, başvuru durumu/geçmişi), Network Hub + kişi detay sayfası (etkileşim/referans geçmişi).
- Testler: `NetworkHubPage.test.tsx`, `JobManagementPage.test.tsx` eklendi — toplam **6/6 geçti**; `npm run build` başarılı.

### Canlı E2E doğrulama (Sprint 2D, gerçek Docker stack üzerinde)
Kullanıcının istediği 10 akışın tamamı, gerçek kullanıcı şifresi bilinmediği için yerel olarak üretilen (kullanıcının gerçek kimlik bilgisiyle **hiçbir ilgisi olmayan**, yalnızca test amaçlı) bir JWT ile tarayıcı/`curl` üzerinden tek tek doğrulandı: profil+CV, proje+yetkinlik ilişkisi, yetkinlik/hedef güncelleme, ilan+başvuru oluşturma, durum değişikliği+geçmiş, network kişisi+kategori, aynı şirket kişileri, referans bağlama, sayfa yenileme + **tam `docker compose restart`** sonrası veri kalıcılığı, ve yetkisiz/hatalı-veri/geçersiz-PDF senaryoları. Bu geçiş sırasında iki gerçek üretim hatası bulunup düzeltildi (bkz. `docs/CHALLENGES.md` #13, #14).

### Bilinen eksik (gap, Sprint 2 kapsamı dışı bırakıldı)
`ApplicationFormDialog` yalnızca oluşturma modunu destekliyordu — mevcut bir başvurunun CV/referans/notlarının sonradan düzenlenmesi yoktu. **2026-12-08 kapanış geçişinde giderildi** (bkz. aşağıdaki bölüm, madde 1).

## 2026-12-08 — Sprint 2 kapanış geçişi (kullanıcı talebiyle, commit öncesi son kontrol)

Kullanıcı Sprint 2 raporunu inceleyip genel geliştirmeleri onayladı, ancak kapatmadan önce 9 maddelik ek bir doğrulama/düzeltme listesi talep etti. Yapılanlar:

1. **Edit Application özelliği tamamlandı.** `ApplicationFormDialog` artık bir `application` prop'u aldığında düzenleme modunda açılıyor (CV, referans, kaynak, başvuru tarihi, notlar önceden dolu; Status alanı **hiç gösterilmiyor**). `JobDetailPage`'e her başvuru satırına bir "Edit" butonu eklendi. Bu sırada gerçek bir backend hatası bulundu ve düzeltildi: `ApplicationService.update()` durumu sessizce değiştirip geçmişe event eklemeden bırakıyordu (bkz. `docs/CHALLENGES.md` #16). Tarayıcıda canlı doğrulandı: not/tarih düzenlendi, durum geçmişi değişmedi.
2. **Master CV ↔ Application CV ayrımı doğrulandı.** Gerçek, LibreOffice ile üretilmiş iki ayrı PDF (Master + Application) yüklendi; bağımsız versiyonlama (`v1..v3` Master, `v1..v2` Application) ve `Application.resumeId` üzerinden belirli bir Application CV sürümünün bir başvuruya bağlanması canlı API ile doğrulandı.
3. **Gerçek PDF E2E testi.** Bu sırada ikinci gerçek bir hata bulundu: Docker named volume'un (`careerpilot_resume_storage`) kök dizini `root:root` sahipliğindeydi, uygulama root olmayan `careerpilot` kullanıcısıyla çalıştığı için her gerçek dosya yazma `Permission denied` ile başarısız oluyordu (bkz. `docs/CHALLENGES.md` #15 — bu yol daha önce yalnızca mock/bellek-içi testlerle dolaylı doğrulanmıştı, hiç canlı test edilmemişti). `Dockerfile`'da kalıcı olarak düzeltildi. Düzeltme sonrası: gerçek PDF yükleme ✅, PDFBox metin çıkarımı ✅, kimlik doğrulamasız indirme 401 ✅, kimlik doğrulamalı indirme orijinal dosyayla byte-byte özdeş ✅, tam `docker compose restart` sonrası dosyalar değişmeden okunabiliyor ✅.
4. **`firstResponseAt` kanıtsız üretilmiyor — doğrulandı.** Kod incelemesi: `ApplicationResponse.from()` bu alanı yalnızca `statusHistory`'den (salt `StatusEvent` kayıtlarından) türetiyor; `statusHistory` yalnızca `ApplicationService.create()`/`changeStatus()` tarafından, yalnızca kullanıcının açıkça tetiklediği isteklerle doldurulur. Kod tabanının tamamında `@Scheduled`/`@Async`/e-posta/webhook entegrasyonu olmadığı `grep` ile doğrulandı. Mevcut `JobModuleTest.firstResponseDateIsDerivedNotStoredDirectly` testi zaten bu davranışı regresyona karşı koruyor.
5. **İki regresyon testi eklendi** (toplam 31→34): `JobModuleTest.searchWithoutAnyQueryParametersDoesNotFail`, `NetworkModuleTest.contactListWithoutAnyQueryParametersDoesNotFail` (null arama parametresi hatası için), `ProfileModuleTest.listEndpointsSucceedOnFreshProfileWithoutExplicitCreation` (readOnly-transaction hatası için, tüm etkilenen servisleri tek testte kapsıyor).
6. **Test verisi temizliği.** Bu ve önceki oturumda E2E doğrulama için oluşturulan, açıkça kurgusal olan kayıtlar silindi: sahte iş ilanı ("Google — Backend Software Engineer" + 2 başvurusu, cascade ile), sahte network kişisi ("Ayşe Yılmaz"), ve bu kapanış geçişinde yüklenen 4 test PDF'i (fiziksel dosyalarıyla birlikte). **Silinmedi** (gerçek kullanıcı verisiyle ayırt edilemediği için, bilinçli olarak): profil adı/hedef pozisyonu, tek manuel-giriş CV kaydı, "Spring Boot" yetkinlik kaydı, "CareerPilot AI" proje kaydı — bunlar kullanıcının gerçekten tutmak isteyebileceği, kendi projesine/geçmişine dair makul içerikler.
7. **Testler yeniden çalıştırıldı:** Backend 34/34 ✅, Frontend 6/6 ✅, `npm run build` ✅ (tip kontrolü dahil).
8. **Git sır taraması:** `.env` izlenmiyor, hiçbir gerçek JWT secret/BCrypt hash/API anahtarı/PDF dosyası değişikliklere dahil değil (yalnızca kaynak kod + dokümantasyon).
9. Bu bölüm + `docs/CHALLENGES.md` (#15, #16) + `docs/sprint-reports/sprint-02.md` güncellendi.
