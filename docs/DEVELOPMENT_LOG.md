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

## 2026-12-08 — Sprint 3A: AI Infrastructure & CV Parsing

### Backend
- `com.careerpilot.ai` modülü ilk kez implemente edildi: `OpenRouterClient`/`OpenRouterClientImpl` (`RestClient` tabanlı OpenAI-uyumlu `chat/completions` çağrısı; yapılandırılabilir zaman aşımı, sınırlı tekrar deneme — yalnızca zaman aşımı/5xx/429 için, 4xx'te asla —, bellek içi dakikalık hız sınırlayıcı, token kullanımı loglaması), `prompt` paketi (`PromptTemplate` arayüzü, `UntrustedContentWrapper` — prompt injection önleme, `CvParsingPromptV1`), `schema` paketi (`CvExtractionResult` + alt kayıtlar, `CvExtractionValidator` — bozuk JSON'u yakalar, kimlik alanı eksik öğeleri eler, liste boyutunu sınırlar), `PiiRedactor` (e-posta/telefon redaksiyonu), ayrı bir `AiExceptionHandler` (`common`'ın `ai`'a bağımlı olmasını önlemek için `common.GlobalExceptionHandler`'dan kasıtlı olarak ayrı).
- `OPENROUTER_MODEL`/`OPENROUTER_API_KEY` boşken `AiNotConfiguredException` (503) — ağ çağrısı hiç yapılmadan; uygulamanın diğer tüm CRUD uç noktaları bundan etkilenmiyor (manuel doğrulandı, bkz. Sprint 3A raporu).
- Flyway `V3__cv_ai_parsing.sql` (V1/V2 hiç değiştirilmedi): `language` tablosu (yeni CV kategorisi) + `resume_parse_result` tablosu (AI önerilerinin onay bekleme alanı). `cache_key` üzerinde **kısmi** unique index (`WHERE status = 'SUCCESS'`) — yalnızca başarılı sonuçlar önbellek olarak eşsiz, başarısız bir deneme aynı girdilerle yeniden denemeyi asla engellemiyor.
- `profile` modülüne eklenenler: tam `Language` CRUD slice'ı (mevcut `Certificate` kalıbının birebir kopyası), `CvParsingService` (`parse`/`getLatest`/`apply`) + `ResumeParseController`. `apply()` yalnızca kullanıcının gönderdiği alt kümeyi, **mevcut** `EducationService`/`WorkExperienceService`/`CertificateService`/`SkillService`/`ProjectService`/`LanguageService`'in `create()` metodlarıyla ekliyor — hiçbir mevcut profil kaydı güncellenmiyor/silinmiyor.
- Teknik yetkinlik seviyesi AI şemasında **hiç yok** (`SkillItem`'da `level` alanı tanımlı değil) — kanıtsız seviye ataması yapısal olarak imkânsız, kullanıcı onay ekranında seviyeyi kendisi girer.
- Testler: `PiiRedactorTest` (4), `CvExtractionValidatorTest` (7, saf unit — bozuk JSON/eksik kimlik alanı/liste sınırı/bilinmeyen alan senaryoları dahil), `CvParsingModuleTest` (6, `@MockitoBean OpenRouterClient` ile — bu projede ilk kez bir Spring bean'in mock'landığı yer; başarılı/bozuk JSON/zaman aşımı/hız sınırı/önbellek/onay senaryoları), `ProfileModuleTest`'e eklenen `languageCrud` testi (13→14). **Toplam 34 → 52 backend testi, 52/52 geçti.**

### Frontend
- `api/types.ts`'e `Language`/`CvExtractionData`/`ResumeParseResult`/`ApplyParseRequest` tipleri eklendi; `api/language.ts` (`createCrudApi` ile) ve `api/cvParse.ts` yeni istemciler.
- `LanguagesTab.tsx` (yeni Profile sekmesi, `CertificatesTab.tsx` kalıbı) ve `CvParseDialog.tsx` (yeni — "Parse with AI" aksiyonu, yükleniyor/hata durumları, 7 kategoriye bölünmüş düzenlenebilir/onaylanabilir önizleme, Skills bölümünde "AI seviye önermez" bilgilendirme notu — Sage & Sand `bg-accent`/`text-accent-foreground` token'larıyla). `ResumesTab.tsx`'e metni çıkarılmış her CV için "Parse with AI" butonu eklendi.
- Testler: `CvParseDialog.test.tsx` (3 — yükleniyor, başarılı önizleme, "AI yapılandırılmamış" hata mesajı; bu projede ilk hata-yolu frontend testi). **Toplam 6 → 9 frontend testi, 9/9 geçti**; `npm run build` başarılı (tip kontrolü dahil).

### Yapılandırma
- `.env.example`'daki AI bloğuna yeni değişkenler eklendi: `OPENROUTER_TIMEOUT_SECONDS`, `OPENROUTER_MAX_RETRIES`, `OPENROUTER_MAX_INPUT_TOKENS`, `OPENROUTER_MAX_OUTPUT_TOKENS`, `OPENROUTER_RATE_LIMIT_PER_MINUTE` (hepsi `application.yml`'de varsayılan değerli). `OPENROUTER_API_KEY`/`OPENROUTER_MODEL` hâlâ boş — model seçimi kullanıcı onayı bekliyor (bkz. CLAUDE.md "Açık kararlar").

### Karşılaşılan problemler
Bkz. `docs/CHALLENGES.md` madde 17–18 (`.env` export sorunu, `getHeaders()` API değişikliği).

### Onay bekleyen adımlar
Commit/push/deployment yapılmadı. Sprint 3B (iş ilanı AI analizi, roadmap, calendar, insights) başlatılmadı. `OPENROUTER_API_KEY`/`OPENROUTER_MODEL` kullanıcı tarafından doldurulmadan gerçek bir AI çağrısı test edilmedi (bkz. `docs/sprint-reports/sprint-03a.md`).

## 2026-12-08 — Sprint 3A kapanış geçişi (gerçek OpenRouter API ile canlı doğrulama)

Kullanıcı Sprint 3A'yı onayladı, `.env` dosyasına gerçek `OPENROUTER_API_KEY` ve `OPENROUTER_MODEL` (`google/gemini-3.1-flash-lite`) değerlerini ekledi ve bir kapanış doğrulama listesi talep etti. Yapılanlar:

1. **`.env` doğrulandı** (anahtar değeri hiç okunmadı/gösterilmedi, yalnızca uzunluk kontrolü yapıldı) — ilk denemede dosya kaydedilmemiş olduğu fark edildi (mtime değişmemişti), kullanıcıya bildirilip yeniden kaydetmesi istendi; ikinci kontrolde doğrulandı.
2. **Gerçek bir yapılandırma eksikliği bulundu ve düzeltildi**: `docker-compose.yml`, Sprint 3A'da eklenen 5 yeni `OPENROUTER_*` değişkenini (timeout/retry/token limitleri/rate limit) backend konteynerine hiç aktarmıyordu — yalnızca `API_KEY`/`MODEL`/`BASE_URL` wire edilmişti (bkz. CHALLENGES.md #20).
3. **Model yetenekleri kontrol edildi** (OpenRouter'ın herkese açık, ücretsiz `/models` uç noktası ile): `google/gemini-3.1-flash-lite` → `response_format`/`structured_outputs` destekleniyor, context 1M token, fiyat $0.25/$1.50 (1M girdi/çıktı). Hesap düzeyindeki veri saklama/eğitim politikası API'den görünmüyor — kullanıcıya `openrouter.ai/settings/privacy` sayfasını kontrol etmesi önerildi.
4. **Backend konteyneri yeniden build edildi** (`docker compose up -d --build backend`), yeni env değişkenlerinin ulaştığı `printenv` ile (değerler gösterilmeden, yalnızca varlık/uzunluk) doğrulandı.
5. **Kurgusal bir CV ile ("Alex Testperson") 3 gerçek, ücretli OpenRouter çağrısı yapıldı** (kullanıcının belirlediği üst sınır): (1) ilk ayrıştırma → başarılı, 7 kategorinin tamamı doğru ve kanıtsız üretim yapılmadan çıkarıldı (909 girdi + 583 çıktı token); (2) `force=true` ile ikinci deneme → **gerçek bir hata bulundu**: AI başarıyla yanıt verip token harcadıktan sonra backend `500` döndü (bkz. CHALLENGES.md #19 — `cache_key` unique index'i, aynı transaction içinde delete+insert sırasında ihlal ediliyordu); (3) düzeltme sonrası aynı senaryo üçüncü (ve bütçedeki son) çağrıyla yeniden denendi → başarılı, aynı satır yerinde güncellendi.
6. **Cache doğrulandı**: `force` olmadan yapılan ikinci bir çağrı 0.13s'de, hiçbir yeni OpenRouter isteği yapmadan (log'da doğrulandı), birebir aynı sonucu döndürdü.
7. **Onay/apply akışı canlı test edildi**: AI'nin önerdiği verinin kasıtlı olarak yalnızca bir alt kümesi (`English` dili ve bazı teknik yetkinlikler hariç tutularak) `apply` edildi — yalnızca gönderilen öğeler oluşturuldu, mevcut gerçek kayıtlar (`Spring Boot` yetkinliği, `CareerPilot AI` projesi) hiç değişmedi (doğrulandı, sonra test kayıtları silindi).
8. **Hassas veri kontrolü**: API anahtarı backend loglarında veya repo dosyalarında aranıp bulunamadı (değer hiç ekrana yazılmadan, kabuk değişkeniyle `grep -F` karşılaştırması yapıldı); `.env` git tarafından izleniyor/stage'li değil.
9. **Token/maliyet raporu**: 3 çağrı toplamı 2727 girdi + 1729 çıktı token; OpenRouter'ın listelenen fiyatıyla (~$0.25/$1.50 per 1M) tahmini maliyet **~$0.003** (bir kuruşun altında).
10. Regresyon testi eklendi: `CvParsingModuleTest.forceReparseAfterSuccessfulCacheUpdatesTheSameRowInsteadOfConflicting` (52→53 backend testi, 53/53 geçti). Frontend testleri yeniden çalıştırıldı (9/9, değişiklik yok).
11. Tüm test verisi (kurgusal CV + ondan türetilen education/work-experience/certificate/skill/project/language kayıtları) API üzerinden temizlendi; gerçek kullanıcı verisi baseline ile birebir karşılaştırılıp değişmediği doğrulandı.
12. `CLAUDE.md` ("Açık kararlar" bölümü kapatıldı, model seçimi "Onaylanan teknik kararlar"a taşındı), `docs/PROJECT_STATUS.md` ve `docs/sprint-reports/sprint-03a.md` güncellendi.

Commit/push/deployment için hâlâ kullanıcı onayı bekleniyor; Sprint 3B başlatılmadı.

## 2026-12-08 — Sprint 3B: AI Job Compatibility Analysis

### Backend
- `com.careerpilot.analysis` modülü ilk kez implemente edildi (Sprint 1'den beri entity-only duran modül): `JobAnalysisService` (`analyze`/`getLatest`), `TechnicalScoreCalculator` (saf, Spring'siz deterministik puanlama fonksiyonu), `ProfileSnapshotBuilder` (Master CV metni + Skill/WorkExperience/Education/Certificate/Language/Project'i AI'ye gönderilecek tek bir metin özetine indirger), `JobAnalysisRepository`/`RequirementRepository`, `JobAnalysisController`.
- `ai` modülüne eklenenler: `JobAnalysisPromptV1` (gereksinim çıkarma + profil eşleştirmeyi tek AI çağrısında birleştirir — eşleştirme gereksinimin kendisine bakmayı gerektirdiği için), `JobRequirementExtractionResult`/`JobRequirementExtractionValidator` (bozuk JSON'u yakalar, kimliksiz öğeleri eler — `CvExtractionValidator` ile aynı desen). Enum alanları (`category`/`importance`/`matchStatus`) kasıtlı olarak ham `String` olarak doğrulanır — `ai` modülü `analysis`'ın enum'larına bağımlı olamaz (bkz. CLAUDE.md modül bağımlılık yönü); güvenli enum dönüşümü çağıran `JobAnalysisService`'te yapılır (tanınmayan `matchStatus` → `UNVERIFIED`, tanınmayan `importance` → `UNSPECIFIED`, tanınmayan `category` → öğe elenir).
- **Puanlama tamamen backend'de, deterministik:** AI yalnızca her gereksinim için nitel bir `matchStatus` üretir; ağırlık (`MANDATORY`=2, `PREFERRED`/`UNSPECIFIED`=1) backend tarafından atanır, AI'nin önerdiği bir ağırlık asla kullanılmaz. `TechnicalScoreCalculator`, Technical Match Score'u yalnızca `SKILL`/`CERTIFICATION`/`SOFT_SKILL` kategorilerinden hesaplar; `EXPERIENCE`/`EDUCATION`/`LANGUAGE` bu puana hiç karışmaz, bunlar için her kategorinin zorunlu gereksinimlerindeki **en kötü durum** ("eligibility") ayrı alanlarda tutulur (o kategoride zorunlu gereksinim yoksa `null` — uygulanamaz, uydurulmaz). `UNVERIFIED` gereksinimler puan hesabından (pay ve payda) tamamen ayrı tutulur; Coverage Rate kaçının değerlendirilebildiğini gösterir.
- Backend, `matchStatus` `MISSING`/`UNVERIFIED` olan bir gereksinim için `userEvidence`'ı AI ne döndürse de **her zaman** `null`'a zorlar — kanıtsız eşleşme hiçbir koşulda gösterilmez (AI talimata uymasa bile).
- Flyway `V4__job_analysis_scoring.sql` (V1/V2/V3 hiç değiştirilmedi): `job_analysis`'a `status`/`outdated`/`error_message`/`input_tokens`/`output_tokens`/3 adet eligibility sütunu eklendi; `requirement`'a `name`/`minimum_level` eklendi, `category` CHECK'i `CERTIFICATION`/`SOFT_SKILL` ile genişletildi. **Sprint 3A'nın cache_key hatası (bkz. CHALLENGES.md #19) burada kasıtlı olarak tekrarlanmadı**: `job_analysis.cache_key` üzerindeki tam `UNIQUE` constraint kaldırılıp `resume_parse_result` ile aynı kısmi unique index (`WHERE status = 'SUCCESS'`) kullanıldı; force re-analysis aynı cache key'e sahip bir `SUCCESS` satırını, eski alt `Requirement`'ları önce silip JobAnalysis'i güncelleyip sonra yeni `Requirement`'ları ekleyerek (delete → update → insert sırası) yerinde güncelliyor.
- **Outdated işaretleme:** Ayrı bir senkronizasyon job'ı/tetikleyici yok (query-time, mevcut Calendar/Insights kararıyla uyumlu) — `getLatest()` her çağrıldığında geçerli iş ilanı metni + profil özetinden güncel bir cache key hesaplanıp saklanan analizin cache key'iyle karşılaştırılır; uyuşmazsa `outdated=true` olarak kaydedilir. `profileVersionHash`, profil/CV/portföy verisinin **herhangi bir alt kaydındaki** değişikliği kapsar (tek bir metin özetinin hash'i).
- Testler: `TechnicalScoreCalculatorTest` (8, saf unit — ağırlıklı puanlama, UNVERIFIED hariç tutma, yetersiz kanıt, eligibility senaryoları), `JobAnalysisModuleTest` (8, `@MockitoBean OpenRouterClient` ile — başarılı çıkarma+puanlama, eksik/doğrulanamayan yetkinlik, yetersiz kanıt, cache+force re-analysis, bozuk JSON→FAILED+502, profil değişince outdated, analiz yokken 404, yetkisiz erişim 401). **Toplam 53 → 69 backend testi, 69/69 geçti.**

### Frontend
- `api/types.ts`'e `RequirementItem`/`JobAnalysis` (+ ilgili enum tipleri) eklendi; `api/jobAnalysis.ts` yeni istemci (`getLatest`/`analyze`).
- `JobAnalysisSection.tsx` (yeni, `features/job/`) — Job Detail sayfasına eklendi: loading/empty (henüz analiz yok, "Analyze with AI")/error/loaded durumları; Technical Match Score + "işe alım garantisi değildir" açıklaması, Coverage Rate, Experience/Education/Language eligibility kartları, Mandatory Requirements/Matched/Partially Matched/Missing Skills/Unverified Requirements bölümleri (her satırda ilan kanıtı + profil kanıtı), outdated uyarı banner'ı + Re-analyze aksiyonu, analiz tarihi+model. Tamamı Sage & Sand token'larıyla (`Badge`'in mevcut `success`/`warning`/`destructive`/`outline` varyantları `MET`/`PARTIAL`/`MISSING`/`UNVERIFIED` ile eşlendi) — ham renk değeri yok.
- Testler: `JobAnalysisSection.test.tsx` (4 — boş durum, puan/coverage/eligibility render'ı, outdated banner, "AI yapılandırılmamış" hata mesajı). **Toplam 9 → 13 frontend testi, 13/13 geçti**; `npm run build` başarılı (tip kontrolü dahil).

### Karşılaşılan problemler
Bkz. `docs/CHALLENGES.md` madde 21 (`@WithAnonymousUser` + paylaşılan `@BeforeEach` kurulumu).

### Kasıtlı olarak kapsam dışı bırakılan (bu sprintte talep edilmedi)
CV Optimizer (FR-09), Interview Preparation (FR-10), toplu/batch ilan analizi, roadmap/calendar/insights entegrasyonu — Sprint 3B talebi yalnızca FR-04'ü (AI Job Compatibility Analysis) kapsıyordu.

### Onay bekleyen adımlar
Commit/push/deployment yapılmadı. Gerçek bir OpenRouter API çağrısı ile canlı doğrulama yapılmadı (kullanıcı talebiyle — tüm testler `@MockitoBean OpenRouterClient` ile mock'landı); canlı doğrulama ayrı onayla yapılacak.

## 2026-12-08 — Sprint 3C: AI CV Optimizer (FR-09) & Interview Preparation (FR-10)

### Backend
- Sprint 1'den beri entity-only duran `preparation` tablosu (hiçbir servis hiç yazmamıştı) iki yeni özellik için genişletildi — yeni tablo çifti açmak yerine, `type` (`CV_SUGGESTION`/`INTERVIEW_GUIDE`) ile ayrılan **tek tablo** kullanıldı; doğrulanmış öneri/konu listeleri `resume_parse_result.extracted_data` ile aynı desenle JSON olarak `content` sütununda saklanır.
- `CvOptimizationService` (`analyze`/`getLatest`): kullanıcının seçtiği Application CV metnini, ilan metnini, `ProfileSnapshotBuilder` ile üretilen doğrulanmış profil özetini ve — varsa — bu ilan için en son başarılı `JobAnalysis`'in MISSING/PARTIAL gereksinimlerini (`buildGapsSummary()`) tek bir AI çağrısında birleştirir. AI yalnızca öneri üretir; **CV hiçbir zaman otomatik değiştirilmez**. `SKILL_TO_HIGHLIGHT`/`PROJECT_TO_HIGHLIGHT` gibi "CV'de olmayan içerik öner" kategorileri, gerçek bir `evidence` (doğrulanmış profil/portföy alıntısı) taşımadıkça backend tarafından tamamen elenir — `JobAnalysisService`'in `matchStatus=MISSING|UNVERIFIED` için `userEvidence`'ı zorla `null`'a çevirmesiyle aynı güven modeli (AI talimata uymasa da).
- `InterviewPreparationService` (`analyze`/`getLatest`): aynı bağlamdan (ilan + profil + varsa Job Analysis boşlukları) kişiselleştirilmiş, konu bazlı bir çalışma rehberi üretir — soru bankası/cevap puanlama/canlı simülasyon **değildir**. `relevantProjects` yalnızca doğrulanmış profil verisindeki gerçek proje adlarını içerir.
- `ai` modülüne eklenenler: `CvOptimizationPromptV1`, `InterviewPreparationPromptV1`, `CvOptimizationExtractionResult`/`Validator`, `InterviewPreparationExtractionResult`/`Validator` — enum alanları (`category`/`priority`) yine kasıtlı olarak ham `String` doğrulanır, güvenli enum dönüşümü çağıran `analysis` servislerinde yapılır (bkz. Sprint 3B'deki aynı mimari kural).
- Flyway `V5__cv_optimization_and_interview_prep.sql` (V1-V4 hiç değiştirilmedi): `preparation.content` nullable yapıldı (FAILED denemelerin saklayacak içeriği yok), `model_used`/`prompt_version`/`cache_key`/`profile_version_hash`/`status`/`outdated`/`error_message`/`input_tokens`/`output_tokens` sütunları eklendi. **`cache_key` baştan kısmi unique index ile tasarlandı** (`WHERE status='SUCCESS'`) — Sprint 3A'nın tam `UNIQUE` constraint hatası (bkz. CHALLENGES.md #19) hiçbir ara adımda tekrarlanmadı.
- Testler: `CvOptimizationModuleTest` (6, `@MockitoBean OpenRouterClient` ile — kanıtsız önerinin elenmesi, cache+force re-analysis regresyonu, bozuk JSON→FAILED+502, CV metni değişince outdated, hiç çalıştırılmamışsa 404, yetkisiz erişim), `InterviewPreparationModuleTest` (6, aynı senaryo seti + konu/gerekçe eksik topic'in elenmesi). **Toplam 69 → 81 backend testi, 81/81 geçti.**

### Frontend
- `api/types.ts`'e `Recommendation`/`CvOptimization`/`StudyTopic`/`InterviewPreparation` (+ ilgili enum tipleri) eklendi; `api/cvOptimization.ts`, `api/interviewPreparation.ts` yeni istemciler.
- `CvOptimizerSection.tsx` (yeni, `features/job/`): Application CV seçme (mevcut `APPLICATION` tipi Resume'lardan) veya yükleme, loading/empty/error/loaded durumları, önceliğe göre sıralanmış öneri kartları (kategori rozeti, mevcut/önerilen ifade, gerekçe, profil kanıtı), outdated banner + Re-analyze.
- `InterviewPreparationSection.tsx` (yeni, `features/job/`): loading/empty/error/loaded durumları, önceliğe göre sıralanmış çalışma başlığı kartları (alt konular, odak noktaları, ilgili projeler, yetkinlik boşluğu), outdated banner + Re-generate.
- `JobDetailPage.tsx`'e her iki bölüm eklendi (`JobAnalysisSection`'ın hemen altına). `CareerDevelopmentPage.tsx`'e bir iş ilanı seçici eklenip, seçilen ilan için aynı iki bileşen (kod tekrarı olmadan yeniden kullanılarak) render edildi — kullanıcı talebindeki "Job Detail ve Career Development'ta erişilebilir olsun" gereksinimini, yeni bir backend endpoint'i gerektirmeden karşılar.
- Testler: `CvOptimizerSection.test.tsx` (5), `InterviewPreparationSection.test.tsx` (4). **Toplam 13 → 22 frontend testi, 22/22 geçti**; `npm run build` başarılı (tip kontrolü dahil).

### Docker & canlı doğrulama (AI çağrısı hariç)
`docker compose build backend frontend` + `up -d` ile imajlar güncellendi (bu kez buildkit lease hatası — CHALLENGES.md #22 — hiç tekrarlanmadı). Backend log'u `V5` migration'ının gerçek geliştirme veritabanına uygulandığını doğruladı; gerçek kullanıcı verisi (`user_profile`/`resume`/`skill`/`project`: 1/1/1/1) migration öncesi/sonrası değişmedi. Yerel test JWT'siyle (gerçek şifreyle ilgisi yok, Sprint 1'den beri aynı yöntem) tarayıcıda her iki yeni bölümün boş durumları hem Job Detail hem Career Development sayfalarında Sage & Sand stiliyle doğru render edildiği görsel olarak doğrulandı — hiçbir "Generate"/"Upload"/"Analyze" butonuna tıklanmadı (gerçek OpenRouter çağrısı tetiklenmemesi için). Doğrulama için oluşturulan test ilanı sonrasında silindi.

### Karşılaşılan problemler (ilk geçiş)
Bu sprintin ilk (mock-only) geçişinde yeni bir teknik sorun bulunmadı (bkz. `docs/sprint-reports/sprint-03c.md` "Mimari kararlar" — V4'ün dersi V5'e baştan uygulandı).

### Onay bekleyen adımlar (ilk geçiş)
Commit/push/deployment yapılmadı, Sprint 3D başlatılmadı. Gerçek bir OpenRouter API çağrısı ile canlı doğrulama yapılmadı; canlı doğrulama ayrı onayla yapılacak.

## 2026-12-08 — Sprint 3C kapanış geçişi (gerçek OpenRouter API ile canlı doğrulama, tamamen izole veritabanı)

Kullanıcı Sprint 3C'yi onaylayıp canlı doğrulama istedi — bu kez ek bir kısıtlamayla: gerçek kişisel veri (profil/CV/skill/proje) OpenRouter'a hiç gönderilmeyecek veya değiştirilmeyecekti. `ProfileSnapshotBuilder`'ın tek-kullanıcılı mimari gereği profildeki **tüm** Skill/Project kayıtlarını koşulsuz gönderdiği (gerçek "Spring Boot"/"CareerPilot AI" kayıtları dahil) kullanıcıya açıklandıktan sonra, kullanıcı **tamamen izole, geçici bir PostgreSQL veritabanı** talep etti.

- **İzolasyon**: zaten çalışan `careerpilot-postgres` container'ında yeni, boş bir veritabanı (`careerpilot_e2e_verification`) açıldı; buna + ayrı bir porta (8081) işaret eden, Docker **dışında** yerel bir `./mvnw spring-boot:run` örneği başlatıldı (gerçek `OPENROUTER_API_KEY`/`MODEL` ile). Flyway V1→V5'in tamamını sıfırdan hatasız uyguladı. Çalışan 3 Docker servisi ve gerçek `careerpilot` veritabanı bu işlem boyunca **hiç dokunulmadan** kaldı.
- **Kurgusal senaryo**: aday "Priya Chen" — fictional Master/Application CV, fictional "Kubernetes" yetkinliği + "Order Fulfillment Service" projesi, fictional "Senior Backend Engineer @ Nimbus Cloud Systems" ilanı. Çağrılardan önce tüm tablo içerikleri tek tek sorgulanıp gerçek veriyle hiçbir ortak değer olmadığı teyit edildi.
- **4 gerçek, ücretli OpenRouter çağrısı yapıldı (hiç retry gerekmedi)**: (1) CV Optimizer ilk analiz — 4 öneri, hepsi `currentPhrasing` veya `evidence` ile kanıtlı (yalnızca SKILL/PROJECT_TO_HIGHLIGHT değil, `WORDING_IMPROVEMENT`/`UNNECESSARY_CONTENT` dahil tüm kategoriler kontrol edildi); (2) Interview Preparation ilk analiz — 4 konu, `relevantProjects` yalnızca gerçekten var olan "Order Fulfillment Service"'i referans aldı, soru bankası/puanlama/simülasyon içeriği yok; (3)-(4) fictional profile yeni bir sertifika eklenip (ücretsiz, outdated tetiklendi, doğrulandı) her iki özellik `force=true` ile yeniden analiz edildi — yeni `preparation` satırları oluşturuldu (eskiler `outdated=true` olarak korundu, silinmedi), yeni sertifika doğru şekilde önerilere/skill-gap'lere yansıdı.
- **Cache (ücretsiz, 4 istek) ve outdated (ücretsiz, 2 DB değişikliği + 2 GET) mekanizmaları canlı doğrulandı**, force re-analysis her iki özellikte de aynı satırı değil **yeni bir satır** oluşturdu (girdi değiştiği için farklı cache key) — `JobAnalysis`'teki "eski sonuç silinmez" tasarımıyla tutarlı.
- **Toplam 6992 token** (4680 girdi + 2312 çıktı), tahmini maliyet **≈ $0.0046**.
- **Frontend'de gerçek sonuçlar görsel doğrulandı** — gerçek Docker frontend'i yerine, izole backend'e işaret eden geçici bir `vite` dev sunucusu (port 5174) kullanıldı, doğrulama sonunda kaldırıldı; gerçek Docker frontend container'ı hiç etkilenmedi.
- **Yeni bir teknik sorun bulundu**: `GET /api/resumes/{id}` `404` yerine `500` döndürüyor (`GlobalExceptionHandler`'da `HttpRequestMethodNotSupportedException` için handler eksik) — CV Optimizer/Interview Preparation'la ilgisiz, **düzeltilmedi**, bkz. CHALLENGES.md #23, Sprint 3E kontrol listesine eklendi.
- **Temizlik**: izole veritabanı `DROP DATABASE` ile silindi, yerel backend süreci durduruldu, geçici `vite` sunucusu + `.env.e2e-verification` kaldırıldı. Gerçek `careerpilot` veritabanına hiç yazma yapılmadı — `user_profile`/`resume`/`skill`/`project` satır içerikleri `md5` hash'iyle doğrulama öncesi/sonrası **birebir aynı** bulundu.
- **Hassas veri kontrolü**: API anahtarı izole backend'in log dosyasında ve tüm repo'da arandı, bulunamadı.
- **Regresyon**: Backend 81/81, Frontend 22/22 yeniden çalıştırıldı, değişiklik yok.
- Sprint 3B'den devreden iki gözlem (yeniden analiz tutarsızlığı, zorunlu deneyimin PARTIAL değerlendirilmesi) + bu geçişte bulunan yeni sorun, `docs/PROJECT_STATUS.md`'deki "Sprint 3E kontrol listesi"ne eklendi — kapsam bu aşamada genişletilmedi.

### Onay bekleyen adımlar
Yerel commit oluşturuldu (`feat: implement AI cv optimizer and interview preparation`). Push/deployment yapılmadı, Sprint 3D başlatılmadı.

## 2026-12-08 — Sprint 3D: Bulk Job Analysis (FR-06) & AI Career Roadmap (FR-07)

### Backend
- `com.careerpilot.analysis`'a `BulkJobAnalysisService`/`Controller` eklendi (FR-06): kullanıcının seçtiği ilanlar üzerinden, **daha önce çalıştırılmış** `JobAnalysis`/`Requirement` sonuçlarını `JobAnalysisService.getLatest()` üzerinden yeniden kullanarak teknoloji sıklığı, Mandatory/Preferred/Unspecified ve Matched/Partial/Missing/Unverified dağılımları, kişisel skill gap listesi ve coverage bilgisi üretir. **Hiçbir AI çağrısı yapmaz** — hiç analiz edilmemiş ilanlar `notAnalyzedJobPostings` listesine, outdated analizler `outdatedJobPostings` listesine eklenir. `TechnologyNormalizer` (yeni), teknoloji adlarını `trim` + `Locale.ROOT` ile küçük harf + boşluk sıkıştırmayla deterministik normalleştirir; aynı teknoloji bir ilan içinde birden fazla gereksinimde geçerse yalnızca en yüksek önem derecesine sahip temsilci sayılır. `TechnicalScoreCalculator.TECHNICAL_CATEGORIES` paket-görünür yapılarak (SKILL/CERTIFICATION/SOFT_SKILL) iki servis arasında tek bir kaynaktan paylaşıldı.
- `com.careerpilot.roadmap`'a `RoadmapService`/`Controller`/`RoadmapRepository`/`RoadmapTaskRepository` eklendi (FR-07) — Sprint 1'den beri entity-only duran `Roadmap`/`RoadmapTask` tabloları ilk kez kullanıldı. Hedef pozisyon + doğrulanmış profil özeti (`ProfileSnapshotBuilder` yeniden kullanıldı) + — opsiyonel — bir Bulk Job Analysis özeti AI'ye gönderilerek sabit 6 aylık bir plan üretilir. Ay bazlı betimsel içerik (`objective`/`prioritySkills`/`technicalSubtopics`/`suggestedPortfolioProjects`/`completionCriteria`/`skillGapRationale`) doğrulanmış JSON olarak `Roadmap.content`'te saklanır; "practical tasks" ise mevcut `RoadmapTask` şeması (hiç değişmeden) kullanılarak ayrı, işaretlenebilir satırlar olarak tutulur. Bir görevin `relatedSkillName`/`relatedProjectName`'i yalnızca profildeki MEVCUT bir Skill/Project'le birebir (büyük/küçük harf duyarsız) ad eşleşmesi varsa bağlanır — eşleşme yoksa `null`, **hiçbir zaman yeni bir Skill/Project otomatik oluşturulmaz** (yetkinlik seviyeleri kullanıcı onayı olmadan asla değişmez). İlerleme yüzdesi her zaman güncel `RoadmapTask` satırlarından backend'de hesaplanır.
- Yeni bağımlılık yönü: `roadmap` → `analysis` (Bulk Job Analysis özetini ve `ProfileSnapshotBuilder`'ı yeniden kullanmak için) — CLAUDE.md'ye eklendi, döngüsel değil.
- `ai` modülüne eklenenler: `RoadmapPromptV1`, `RoadmapExtractionResult`/`RoadmapValidator` (ay doğrulama: `monthIndex`/`objective` eksikse ele, 1-6 aralığı dışını ele, yinelenen `monthIndex`'te ilkini tut, listeleri sınırla).
- Flyway `V6__ai_career_roadmap.sql` (V1-V5 hiç değiştirilmedi): `roadmap`'a cache/status/outdated/token/content/source_job_posting_ids sütunları eklendi (`job_analysis`/`preparation` ile birebir aynı desen); `roadmap_task`'ta **hiçbir şema değişikliği yapılmadı**.
- Testler: `TechnologyNormalizerTest` (3, saf unit), `RoadmapValidatorTest` (8, saf unit — ay doğrulama senaryoları), `BulkJobAnalysisModuleTest` (8, `@MockitoBean OpenRouterClient` ile — normalizasyon/dedup, not-analyzed/outdated listeleri, boş teknik veri seti, boş seçim reddi, AI çağrısı yapılmadığının doğrulanması), `RoadmapModuleTest` (8 — 6 ay üretimi + exact-name linking, eksik hedef pozisyon, cache+force, bozuk JSON→FAILED+502, outdated, görev tamamlama+ilerleme yüzdesi). **Toplam 81 → 108 backend testi, 108/108 geçti.**

### Frontend
- `api/types.ts`'e Bulk Job Analysis ve Roadmap tipleri eklendi; `api/bulkJobAnalysis.ts`, `api/roadmap.ts` yeni istemciler.
- `BulkJobAnalysisSection.tsx` (yeni, `features/job/`) — Job Management sayfasına eklendi: pozisyon/kıdem filtreli ilan seçici (Not analyzed/Outdated rozetleriyle), coverage/dağılım istatistik kartları (basit CSS çubuklarıyla — Recharts bu ilk kullanım için bilinçli olarak eklenmedi), teknoloji sıklık tablosu, skill gap rozetleri.
- `RoadmapSection.tsx` (yeni, `features/roadmap/`) — Career Development sayfasına eklendi: genel ilerleme çubuğu, 6 ay kartı (objective/priority skills/subtopics/tasks checkbox'ları/proje fikirleri/tamamlanma kriterleri/skill gap gerekçesi), opsiyonel genişletilebilir "Bulk Analysis'ten ilan dahil et" seçici, outdated banner + Re-generate.
- Testler: `BulkJobAnalysisSection.test.tsx` (2), `RoadmapSection.test.tsx` (5). **Toplam 22 → 29 frontend testi, 29/29 geçti**; `npm run build` başarılı.

### Docker & doğrulama (AI çağrısı hariç)
`docker compose build backend frontend` ilk denemede `RoadmapSection.test.tsx`'teki kullanılmayan bir import yüzünden `tsc -b` hatasıyla başarısız oldu — yerel olarak hemen düzeltilip yeniden build edildi (bkz. CHALLENGES.md'ye eklenmedi, çünkü üretim kodu değil, bu sprintte yeni yazılmış bir test dosyasındaki basit bir hataydı). `V6` migration gerçek Docker veritabanına sorunsuz uygulandı; gerçek kullanıcı verisi (1/1/1/1) değişmeden korundu. Yerel test JWT'siyle tarayıcıda her iki yeni bölümün boş durumları doğru render edildiği görsel olarak doğrulandı — hiçbir "Generate"/"Analyze" butonuna tıklanmadı.

### Karşılaşılan problemler
Bkz. `docs/CHALLENGES.md` madde 24 (`TechnologyNormalizer`'ın Türkçe yerel ayarda `toLowerCase()` ile bozulması — `Locale.ROOT` ile düzeltildi).

### Onay bekleyen adımlar (ilk geçiş)
Commit/push/deployment yapılmadı, Sprint 3E başlatılmadı. Gerçek bir OpenRouter API çağrısı ile canlı doğrulama yapılmadı; Sprint 3C'deki izole test veritabanı yöntemiyle ayrı onayla yapılacak.

## 2026-12-08 — Sprint 3D kapanış geçişi (gerçek OpenRouter API ile canlı doğrulama, izole veritabanı)

Kullanıcı Sprint 3D'yi onaylayıp canlı doğrulama istedi — Sprint 3C'deki izole veritabanı yöntemi yeniden kullanıldı, en fazla 3 ücretli çağrı sınırıyla. Bulk Job Analysis'in "birkaç farklı analiz sonucu" ihtiyacını ücretsiz karşılamak için **yerel bir sahte (stub) OpenRouter sunucusu** eklendi (yalnızca seeding için; gerçek `OpenRouterClientImpl` kod yolu aynen çalışır, hiç ücret oluşmaz).

- **İzolasyon**: aynı teknik — ayrı veritabanı (`careerpilot_e2e_verification`) + ayrı yerel backend (port 8081). Önce `OPENROUTER_BASE_URL` yerel stub'a (port 8092) işaret edecek şekilde başlatılıp 3 fictional ilan analizi ücretsiz üretildi; sonra backend gerçek OpenRouter yapılandırmasıyla yeniden başlatılıp yalnızca Roadmap'in 3 çağrısı için kullanıldı.
- **Bu geçişte üç gerçek, ciddi backend hatası bulunup düzeltildi** (hepsi `docs/CHALLENGES.md` #25-27'de detaylandırıldı):
  1. `BulkJobAnalysisService.candidates()` `readOnly=true` idi ama içeride yazabilen `jobAnalysisService.getLatest()`'i çağırıyordu — CHALLENGES.md #13'ün bir tekrarı. `readOnly` kaldırıldı.
  2. **Daha ciddi**: `getLatest()`'in attığı `ResourceNotFoundException`, çağıran tarafından hemen yakalansa bile kendi `@Transactional` sınırından geçerken paylaşılan transaction'ı rollback-only işaretliyordu — "ilan hiç analiz edilmemiş" (Bulk Job Analysis'in en sık karşılaşacağı senaryo) tamamen çalışmaz durumdaydı. `JobAnalysisService`'e istisna fırlatmayan bir `findLatestIfExists()` (Optional dönen) eklendi, `BulkJobAnalysisService`'teki iki döngü buna geçirildi.
  3. `ProfileSnapshotBuilder.build()`, `Project.relatedSkills`'in (bir `HashSet`, `Skill` equals/hashCode override etmiyor) sırasız yinelemesi yüzünden **deterministik değildi** — aynı, değişmeyen profille art arda iki çağrı farklı `profileVersionHash` üretebiliyordu. Bu, dört AI özelliğinin (JobAnalysis/CvOptimization/InterviewPreparation/Roadmap) TAMAMININ önbellek anahtarını etkiliyordu — sahte "outdated" işaretlemesi ve gereksiz (ücretli) yeniden analiz riski. `.sorted()` eklenerek düzeltildi; regresyon testi: `ProfileSnapshotBuilderTest`.
  - Üçü de **109 otomatik testin hiçbirinde ortaya çıkmadı** — `@IntegrationTest`'in kendi dış `@Transactional`'ı (readOnly olmayan) fiziksel transaction'ı zaten açtığı ve aynı Hibernate oturumu Skill nesnelerini önbelleğe aldığı için, yalnızca gerçek bir HTTP isteğinin kendi taze transaction'ını/oturumunu açtığı canlı testte ortaya çıkabilirlerdi.
- **Bulk Job Analysis**: 4 fictional ilan (3'ü analiz edilmiş, 1'i edilmemiş) ile normalizasyon ("Java"/"java" tek teknoloji olarak birleşti), ilan başına tek sayım, frekans/dağılım/coverage hesapları elle doğrulanan değerlerle **birebir eşleşti**; outdated tetiklendi (profil değişikliği, ücretsiz) ve doğru yansıdı; tek ilanla da (minimum sayı zorunluluğu yok) ve boş listeyle (400 reddi) test edildi; stub'ın istek sayacı Bulk Job Analysis çağrılarıyla **hiç artmadı** (AI çağrısı yapılmadığı doğrulandı).
- **AI Career Roadmap — 3 gerçek, ücretli çağrı (hiç retry gerekmedi)**: (1) toplu analiz OLMADAN 6 aylık bir plan — gerçek profil kanıtına (Kubernetes 2/5, Java 4/5, "Internal Tooling Platform" projesi) dayalı, uygulanabilir/ölçülebilir görevler; (2) toplu analiz KULLANARAK bağımsız ikinci bir plan (aynı ilanlardan talep verisiyle: Terraform/Python/Django önceliklendirildi, gerçek skill-gap gerekçeleriyle); (3) profile yeni bir yetkinlik eklenip (ücretsiz, outdated doğrulandı) force re-analysis — yeni planın yeni yetkinliği doğru yansıttığı doğrulandı. Görev tamamlama + ilerleme yüzdesi canlı doğrulandı (2/6→33.33%); yetkinlik seviyeleri görev tamamlandıktan sonra da **hiç değişmedi**. İlk planın 2 tamamlanmış görevi, ikinci/üçüncü plan üretildikten SONRA da veritabanında **değişmeden** kaldığı doğrulandı (geçmiş korunuyor, yalnızca "latest" değişiyor).
- **Toplam 7751 token** (3398 girdi + 4353 çıktı), tahmini maliyet **≈ $0.0074**.
- **Frontend'de gerçek sonuçlar görsel doğrulandı** — geçici `vite` dev sunucusu (port 5174) ile; Career Development sayfasında 6 aylık plan (checkbox'lar canlı tıklanıp ilerleme anında güncellendi, sonra geri alındı), Job Management sayfasında Bulk Job Analysis sonucu (coverage/dağılım/teknoloji tablosu/skill gap rozetleri) gerçek Docker frontend'i hiç etkilenmeden doğrulandı.
- **Temizlik**: izole veritabanı + stub sunucu + geçici `vite` sunucusu + `.env.e2e-verification` kaldırıldı. Gerçek `careerpilot` veritabanına hiç yazma yapılmadı — satır içerikleri `md5` hash'iyle doğrulama öncesi/sonrası **birebir aynı** bulundu.
- **Hassas veri kontrolü**: API anahtarı izole backend/stub log dosyalarında ve tüm repo'da arandı, bulunamadı.
- **Regresyon**: Backend **109/109** (+1 yeni regresyon testi), Frontend **29/29**, `npm run build` hatasız.
- Sprint 3E kontrol listesine bir madde daha eklendi (Türkçe validation mesajı — bkz. CHALLENGES.md #27 altındaki not); önceki üç madde korundu.

### Onay bekleyen adımlar
Yerel commit oluşturuldu (`feat: implement bulk job analysis and AI career roadmap`). Push/deployment yapılmadı, Sprint 3E başlatılmadı.

## 2026-12-08 — Sprint 3E: Integration Tests & Stabilization

Yeni özellik yok — Sprint 3D kapanışında bulunan 3 hatanın regresyon testleri, Sprint 3E kontrol listesindeki 4 bekleyen teknik sorun, ve 5 AI özelliğinin eksik test kapsamı. Son yerel commit: `e3f5ecb`.

### 1. Bekleyen teknik sorunlar
- **Yeniden analiz tutarsızlığı**: `OpenRouterProperties.temperature` eklendi (varsayılan 0.2, `OPENROUTER_TEMPERATURE` ile override edilebilir, `OpenRouterClientImpl` üzerinden tüm AI özellikleri için geçerli). `JobAnalysisPromptV1`'e "bir teknoloji her zaman kendi SKILL'i olarak çıkarılmalı, bir EXPERIENCE açıklamasına gömülerek değil" kuralı eklendi (prompt versiyonu `v2`'ye yükseltildi — cache key'in bir parçası, eski önbelleklenmiş analizlerle çakışmaz). `JobAnalysisService.buildRequirements()`'a, tek bir AI yanıtı içinde aynı teknik gereksinimin farklı büyük/küçük harfle birden fazla çıkarılması durumunda `TechnologyNormalizer` ile normalleştirip en yüksek önem derecesine sahip olanı tutan bir dedup adımı eklendi (`BulkJobAnalysisService`'teki aynı kuralın tekrar kullanımı). **LLM çıktısının tamamen deterministik olduğu iddia edilmiyor.**
- **Zorunlu deneyim "NOT MET"**: Backend'in `experienceEligibility`/`educationEligibility`/`languageEligibility` alanları zaten Technical Score'dan bağımsızdı (`TechnicalScoreCalculator` bunları hiç puana katmıyor) — eksik olan, bunun frontend'de belirsiz bir "MISSING" rozetiyle gösterilmesiydi. `JobAnalysisSection.tsx`'e eligibility kartlarına özgü bir etiketleme eklendi (`MISSING` → "Not Met", `PARTIAL` → "Partially met", vb.) — backend'deki JSON alan değerleri değişmedi, yalnızca UI etiketi.
- **405 fix**: `GlobalExceptionHandler`'a `HttpRequestMethodNotSupportedException` → 405 handler'ı eklendi (bkz. CHALLENGES.md #23).
- **İngilizce validation mesajı**: `CareerPilotBackendApplication`'a bir static `Locale.setDefault(Locale.US)` bloğu eklendi — hem `main()`'de hem `@SpringBootTest`'lerde (ikisi de bu sınıfı yapılandırma kaynağı olarak yükler) JVM varsayılan yerel ayarından bağımsız çalışır.

### 2. Transaction ve cache regresyon testleri
Sprint 3D'de bulunan üç hatanın (#25/#26/#27) 109 otomatik testin hiçbirinde ortaya çıkmamasının kök nedeni, `@IntegrationTest`'in sınıf seviyesindeki `@Transactional`'ının tüm test metodu boyunca TEK bir fiziksel transaction/Hibernate oturumu paylaştırmasıydı. Yeni bir meta-anotasyon eklendi: `NonTransactionalIntegrationTest` (`@IntegrationTest` ile birebir aynı ama `@Transactional` YOK) — her `mockMvc` çağrısı gerçek bir üretim isteğinde olduğu gibi kendi taze transaction'ını/oturumunu açar. Bu anotasyonla `TransactionBoundaryRegressionTest` (5 test) yazıldı: analiz edilmiş+edilmemiş ilanların birlikte toplu analizi (#26 senaryosu), outdated bayrağının readOnly olmayan bir transaction'da doğru güncellenmesi (#25 senaryosu), `ProfileSnapshotBuilder`'ın hash'inin TAMAMEN AYRI iki HTTP isteği/transaction/Hibernate oturumu arasında kararlı kalması (#27 senaryosu, önceden hiç doğru test edilemiyordu), cache+force re-analysis, ve yeni bir roadmap üretildiğinde önceki planın görev ilerlemesinin kaybolmaması. Rollback olmadığı için her test `@AfterEach`'te kendi verisini `job_posting`/`user_profile` `deleteAll()` ile (CASCADE) temizliyor — test sonrası `careerpilot_test` veritabanı doğrulanıp **sıfır artık satır** bulundu.

### 3. AI entegrasyon kontrolleri
Mevcut test kapsamı incelendi: bozuk JSON (5 özellikte de vardı), rate-limit/provider-error/503 (merkezi `AiExceptionHandler` + `CvParsingModuleTest` üzerinden zaten kanıtlıydı), kanıtsız öneri/uydurma guard'ları (5 özellikte de farklı biçimlerde vardı — validator seviyesinde veya modül testi seviyesinde). İki gerçek eksik bulundu ve kapatıldı: (1) `openRouterClient.complete()`'in kendisinin fırlattığı (ör. zaman aşımı) catch bloğu — JobAnalysis/CvOptimization/InterviewPreparation/Roadmap'in HİÇBİRİNDE test edilmiyordu (yalnızca CvParsing'de vardı) — dördüne de birer `aiTimeoutBeforeAnyCompletionIsPersistedAsFailedAndReturns504` testi eklendi; (2) CV Parsing'in diğer dört özellikte var olan "yetkisiz erişim" regresyon testi eksikti — eklendi. Hiçbir gerçek, ücretli OpenRouter çağrısı yapılmadı.

### 4. Veri güvenliği ve kullanıcı deneyimi
`ProfileSnapshotBuilder`/`PiiRedactor`/`UntrustedContentWrapper` incelendi: profil özetinde ad/e-posta/telefon gibi doğrudan PII alanı YOK (yalnızca hedef pozisyon/yetkinlik/deneyim/eğitim/proje metni), serbest metin (Master/Application CV, iş ilanı) her 5 AI özelliğinde de AI'ye gönderilmeden önce `PiiRedactor.redact()` ile e-posta/telefon temizleniyor. Prompt-injection koruması (`UntrustedContentWrapper`) tüm "ham, dış kaynaklı metin" (ilan metni, CV metni) içeren prompt'larda tutarlı biçimde kullanılıyor; Roadmap'in prompt'u ham dış metin almadığı için (yalnızca backend-hesaplanan özetler + kullanıcının kendi yazdığı hedef pozisyon) kasıtlı olarak sarmalamıyor. 5 AI özelliğinin tamamının frontend bölümü `getLatest()`'i mount'ta çağırıyor — geçmiş/son sonuç erişimi hiçbiri değişmedi. `.env`'deki gerçek `OPENROUTER_API_KEY` repo'da ve backend/Docker loglarında arandı, **sıfır eşleşme** bulundu.

### 5. Kapanış
- Backend **122/122** geçti (+13 yeni test), Frontend **30/30** geçti (+1 yeni test), `npm run build` hatasız.
- Hem backend hem frontend Docker imajı yeniden build edildi, `docker inspect` ile imaj/konteyner timestamp'leri karşılaştırılıp **gerçekten güncellendiği** teyit edildi (bkz. CHALLENGES.md #22'deki aynı doğrulama deseni).
- **İzole canlı HTTP doğrulaması** (ayrı veritabanı `careerpilot_e2e_verification` + ayrı yerel backend, port 8081 + yerel stub OpenRouter sunucusu, port 9201 — Sprint 3C/3D'deki aynı teknik): 405 fix, İngilizce validation mesajı, #26 senaryosu (analiz edilmiş+edilmemiş ilanların birlikte toplu analizi) ve #27 senaryosu (profil snapshot hash'inin ayrı HTTP istekleri arasında kararlılığı) gerçek ağ HTTP istekleriyle doğrulandı. Ardından 405 fix'i gerçek Docker backend'ine karşı (var olmayan bir kaynak ID'siyle, salt-okunur) da doğrulandı — gerçek veri hiç değişmedi.
- **Temizlik**: izole veritabanı (`DROP DATABASE`) + yerel backend süreci + stub sunucu süreci + tüm geçici dosyalar kaldırıldı; `data/resumes` klasöründe doğrulama penceresinde oluşmuş hiçbir dosya olmadığı teyit edildi.
- `docker compose ps` → **3/3 ayakta**.

### Onay bekleyen adımlar
Commit/push/deployment yapılmadı, Sprint 4 başlatılmadı — kullanıcı onayı bekliyor.

## Sprint 4 — Dashboard, Career Calendar, Application Insights (2026-12-09)

- **Başlangıç incelemesi**: `firstResponseAt`/`interviewDates` semantiği hatalı bulundu (bkz. CHALLENGES #29). Planlanan mülakat zamanı ve geri dönüş kaynağı olmadan Dashboard/Calendar/Insights'ın gereksinimleri doğru karşılanamazdı → **V7 migration** (tek, eklemeli; önceki migration'lar değişmedi).
- **4C Insights**: saf `InsightsCalculator` + `ApplicationFacts` (DB/AI'sız); durum geçmişinden funnel; yetersiz örnekte (<3) oran/ortalama `null`. Birim testleri (9) + entegrasyon testleri.
- **4B Calendar**: query-time aggregation; otomatik 4 kaynak + manuel CRUD; `Clock` (Europe/Istanbul) bean'i; `FollowUpService` ve `ActiveRoadmapProvider` ortak kural kaynakları.
- **4A Dashboard**: tek `GET /api/dashboard`, salt okunur; roadmap yüzdesi gerçek görev satırlarından; boş veride uydurma değer yok.
- **Frontend**: Dashboard, Calendar (aylık ızgara, filtreler, seçili gün, yaklaşan, manuel etkinlik formu), Insights (Recharts + Sage & Sand token'ları, filtreler), durum değiştirme diyaloğu (kaynak + mülakat zamanı), `lib/istanbul.ts`.
- **Testler**: backend 126 → **149** (+23), frontend 32 → **49** (+17); `npm run build` başarılı.
- **Docker**: yalnızca backend+frontend imajları yeniden build edildi, 3/3 servis ayakta, V7 gerçek veritabanına uygulandı; satır sayıları öncesi/sonrası birebir aynı (yedek alındı).
- **Tarayıcı doğrulaması**: gerçek veriye dokunmamak için geçici veritabanı + yerel backend (8081) + geçici vite (5174), tamamen kurgusal veri; masaüstü ve mobil (375px) kontrol edildi; hepsi sonrasında silindi.
- **AI maliyeti**: 0 (hiçbir OpenRouter çağrısı yapılmadı; testler `OpenRouterClient`'a hiç dokunmaz).
- Commit/push/deployment **yapılmadı**.

## Sprint 5 — Product Experience & Core Improvements (2026-12-09)

Ayrıntı: `docs/sprint-reports/sprint-05.md`. Özet: kritik hata düzeltmeleri (beyaz ekran, Resume AI, imaj doğrulaması), V8 migration (skill/learning goal ayrımı + profil alanları), Dashboard yeniden düzenleme, profesyonel Profile Overview + fotoğraf + Word CV export, Import Skills iyileştirmesi + 25 yetkinlik JSON'u. **Kimlik doğrulama/çok kullanıcılı geçiş uygulanmadı**: ADR-0006 (etki analizi + migration planı) kullanıcı onayı bekliyor.

## 2026-12-09 — Sprint 5: çok kullanıcılı auth (ADR-0006) uygulandı
V9 migration, `app_user`, JWT subject=id, `common.CurrentUser`, tüm repository/servislerde sahiplik filtresi, `userId` AI cache anahtarlarında, frontend Sign in/Sign up/Logout. Backend 168 test, frontend 66 test geçti. V9 önce gerçek verinin klonunda denendi, sonra gerçek DB'ye uygulandı; içerik özetleri öncesi/sonrası birebir aynı.

## 2026-12-09 — Sprint 6: Smart Job Management & Career Intelligence
V10 migration, kontrollü/düzenlenebilir roadmap + geçmiş, Smart/Bulk Import, Arbeitnow Discovery (LinkedIn desteklenmiyor), Market & Skill Gap, ret analizi (belirtilen/çıkarılan ayrı), kullanıcı isteğiyle kariyer raporları. Ayrıntı: `docs/sprint-reports/sprint-06.md`, ADR-0007. Backend 200/200 (1 eski test düzeltildi), frontend 74/74, build temiz, V10 gerçek DB'de, veri korundu. Commit/push yapılmadı.

## 2026-12-09 — Sprint 7: Unified AI Career Assistant
Dashboard'da AI Job Analyzer: URL/metin → tek AI çağrısıyla uyumluluk + kişiselleştirilmiş CV stratejisi + portföy projeleri + network eşleşmesi + eylemler; önce analiz, sonra kaydet/takip et (taslak ilan). Güvenli URL çekme (SSRF korumalı), deterministik kariyer önerileri (Dashboard). V11, ADR-0008. Backend 245/245, frontend 82/82. Gerçek OpenRouter çağrısı yapılmadı (ayrı onay bekliyor). Ayrıntı: `docs/sprint-reports/sprint-07.md`. Commit/push yapılmadı.

## 2026-12-10 — Final User Acceptance Fixes

Arayüz sadeleştirme (Job Management, My Skills), analiz doğruluğu (deneyim aralıkları, kanıt korumaları), ortak analiz kapsamı, Settings ve V14. Kararlar: kural/prompt/dil değişikliği mevcut analizleri "outdated" yapmaz; dil tercihi `common.AiPreferences` üzerinden okunur (yeni modül bağımlılık yönü yok); parola değişimi `token_version` ile diğer oturumları kapatır. Ayrıntı: `sprint-reports/sprint-07.md`.
