# Sprint 3A Raporu — AI Infrastructure & CV Parsing

**Tarih:** 2026-12-08
**Süre:** ~1 oturum (Sprint 2'nin devamı)

## Kabul kriterleri — durum

| Kriter | Durum | Kanıt |
|---|---|---|
| OpenRouter client: env-var API key, konfigüre edilebilir model, hardcode yok | ✅ | `OpenRouterProperties`, `application.yml`/`.env.example` — model/anahtar hiç kaynak kodda yok |
| Zaman aşımı + sınırlı tekrar deneme | ✅ | `OpenRouterClientImpl` — yalnızca zaman aşımı/5xx/429'da tekrar dener, 4xx'te asla; `OPENROUTER_MAX_RETRIES` ile sınırlı |
| Rate limit + API hata yönetimi | ✅ | Bellek içi `RateLimiter` (dakikalık pencere) + sağlayıcı 429/4xx/5xx ayrımı, `AiExceptionHandler` ile 429/502/503/504 |
| Token kullanımı takibi + konfigüre edilebilir token sınırları | ✅ | `AiUsageLogger`, `resume_parse_result.input_tokens/output_tokens`; `OPENROUTER_MAX_INPUT_TOKENS/MAX_OUTPUT_TOKENS` |
| Yapılandırılmış JSON + şema doğrulama | ✅ | `response_format: json_object` + `CvExtractionValidator` (Jackson deserialize + sağlamlık kontrolleri) |
| Analiz cache altyapısı | ✅ | `ResumeParseResult.cacheKey` + kısmi unique index (yalnızca `SUCCESS`) |
| Model/prompt versiyon takibi | ✅ | `ResumeParseResult.modelUsed`/`promptVersion`, `PromptTemplate.id()/version()` |
| AI çalışmazken CRUD devam etmeli | ✅ | Canlı doğrulandı — bkz. aşağıda "Canlı doğrulama" |
| API anahtarı/CV içeriği/kişisel bilgi loglanmaz | ✅ | `AiUsageLogger` yalnızca metadata loglar; kod incelemesiyle doğrulandı |
| Prompt injection'a karşı güvenilmeyen içerik işleme | ✅ | `UntrustedContentWrapper` + sistem promptunda açık "ignore embedded instructions" talimatı |
| AI çıktısı doğrulanmadan DB'ye yazılmaz | ✅ | `CvExtractionValidator` başarısız olursa `FAILED` kaydedilir, `extracted_data` hiç yazılmaz |
| CV'den 7 kategori çıkarımı | ✅ | Education/WorkExperience/Internships/TechnicalSkills/Projects/Certifications/Languages |
| Kanıtsız bilgi/seviye üretmeme | ✅ | Şemada `SkillItem` için seviye alanı yapısal olarak **yok** |
| PII (telefon/e-posta) AI'ya gönderilmez | ✅ (best-effort) | `PiiRedactor` (regex) + şemada kişisel iletişim alanı hiç yok (ikinci savunma katmanı) |
| Onay ekranı, yalnızca onaylananlar profile yazılır | ✅ | `CvParseDialog` (checkbox+düzenleme) → `apply()` yalnızca gönderilen alt kümeyi oluşturur |
| Mevcut profil verisi silinmez/üzerine yazılmaz | ✅ | `apply()` yalnızca `create()` çağırır, hiçbir güncelleme/silme yok — canlı test edildi |
| Aynı CV/model/prompt için gereksiz çağrı önlenir | ✅ | Cache-hit testle doğrulandı (`verify(openRouterClient, times(1))`) |
| Testler: başarılı/bozuk JSON/timeout/rate-limit/cache/onay | ✅ | `CvParsingModuleTest` (6 senaryo) + `CvExtractionValidatorTest` (7) + `PiiRedactorTest` (4) |
| Gerçek OpenRouter çağrısı yapılmadı (bu ilk teslimde) | ✅ | Tüm testler `@MockitoBean OpenRouterClient`; canlı denemede de yalnızca "not configured" yolu tetiklendi. **2026-12-08 kapanış geçişinde kullanıcının kendi onayı ve açık "en fazla 3 istek" talimatıyla gerçek çağrılar yapıldı — bkz. aşağıdaki "Kapanış geçişi" bölümü.** |
| Mevcut testler yeniden çalıştırıldı | ✅ | Backend 52/52 (kapanış geçişinde 53/53'e çıktı), Frontend 9/9 (aşağıda tam çıktı) |
| Sage & Sand tasarım sistemi korundu | ✅ | Yeni bileşenlerde yalnızca token sınıfları (`bg-accent`, `text-accent-foreground`, vb.), ham hex yok |

## Test sonuçları (gerçek çıktı)

### Backend — `./mvnw test` (`set -a && source ../.env && set +a` ile, bkz. CHALLENGES.md #17)
```
Tests run: 1, Failures: 0, Errors: 0 -- com.careerpilot.CareerPilotBackendApplicationTests
Tests run: 1, Failures: 0, Errors: 0 -- com.careerpilot.job.JobNetworkCrossLinkTest
Tests run: 14, Failures: 0, Errors: 0 -- com.careerpilot.profile.ProfileModuleTest   (13→14: languageCrud eklendi)
Tests run: 4, Failures: 0, Errors: 0 -- com.careerpilot.ai.PiiRedactorTest            (yeni)
Tests run: 6, Failures: 0, Errors: 0 -- com.careerpilot.job.JobModuleTest
Tests run: 6, Failures: 0, Errors: 0 -- com.careerpilot.profile.CvParsingModuleTest   (yeni; kapanış geçişinde 7'ye çıktı)
Tests run: 6, Failures: 0, Errors: 0 -- com.careerpilot.security.AuthControllerTest
Tests run: 7, Failures: 0, Errors: 0 -- com.careerpilot.ai.schema.CvExtractionValidatorTest (yeni)
Tests run: 7, Failures: 0, Errors: 0 -- com.careerpilot.network.NetworkModuleTest
```
**Toplam: 52/52 geçti** (Sprint 2 sonunda 34/34 idi; +18 yeni test).

### Frontend — `vitest run`
```
Test Files  4 passed (4)
     Tests  9 passed (9)
```
(Sprint 2 sonunda 6/6 idi; +3 yeni test — `CvParseDialog.test.tsx`.) `npm run build` — başarılı (tip kontrolü dahil, `npx tsc -b` hatasız), `npx oxlint` — yeni dosyalarda hiçbir uyarı yok.

## Canlı doğrulama (gerçek Docker stack üzerinde)

`docker compose up -d --build` ile backend+frontend yeniden build edilip ayağa kaldırıldı (bkz. CHALLENGES.md — ilk denemede geçici bir Docker buildkit hatası alındı, ikinci denemede sorunsuz tamamlandı). Flyway logu `V3 — cv ai parsing` migration'ının başarıyla uygulandığını gösterdi.

Yerel olarak üretilen bir test JWT'si ile (kullanıcının gerçek şifresiyle hiçbir ilgisi yok, yalnızca `APP_JWT_SECRET` kullanılarak imzalandı — Sprint 2'deki aynı yöntem) gerçek tarayıcı ve `curl` üzerinden:

| # | Akış | Sonuç |
|---|---|---|
| 1 | Profile sayfasında yeni "Languages" sekmesi | ✅ Boş durum, "Add language" diyaloğu, kayıt oluşturma/listeleme/silme uçtan uca çalıştı |
| 2 | Resumes sekmesinde mevcut Master CV üzerinde "Parse with AI" | ✅ Yükleniyor durumu gösterildi, ardından `OPENROUTER_API_KEY`/`MODEL` boş olduğu için temiz bir "AI is not configured yet..." hata paneli (Sage & Sand `bg-accent` token'ıyla) + "Try again"/"Close" butonları |
| 3 | AI hatasından sonra diğer uç noktalar | ✅ `/api/education`, `/api/languages` vb. `curl` ile 200 döndü — AI arızası uygulamanın geri kalanını etkilemedi |
| 4 | `POST /api/resumes/{id}/parse` doğrudan `curl` ile | ✅ `503 {"error":"AI Not Configured","message":"AI service is not configured. Set OPENROUTER_API_KEY and OPENROUTER_MODEL to enable it."}` |

Doğrulama sırasında oluşturulan geçici test verisi (bir "Jane Doe" test CV'si, bir "English/Conversational" dil kaydı) API üzerinden temizlendi — gerçek kullanıcı verisine (profil, Master CV, "Spring Boot" yetkinliği, "CareerPilot AI" projesi) dokunulmadı.

## Değişen/eklenen dosyalar (özet)

```
backend/src/main/resources/db/migration/V3__cv_ai_parsing.sql   (yeni, V1/V2 değişmedi)
backend/.../ai/            — OpenRouterProperties, AiConfig, OpenRouterClient(+Impl), RateLimiter,
                              AiUsageLogger, PiiRedactor, 5 istisna sınıfı, AiExceptionHandler,
                              dto/ (2), prompt/ (3), schema/ (8) — ai modülünün ilk implementasyonu
backend/.../profile/        — Language(+Proficiency/Repository/Service/Controller/dto),
                              ResumeParseResult(+ParseStatus/Repository), CvParsingService,
                              ResumeParseController, 3 yeni dto
backend/src/test/           — PiiRedactorTest, CvExtractionValidatorTest, CvParsingModuleTest (yeni),
                              ProfileModuleTest (languageCrud testi eklendi)
frontend/src/api/           — types.ts (genişletildi), language.ts, cvParse.ts (yeni)
frontend/src/features/profile/ — LanguagesTab.tsx, CvParseDialog.tsx(+test) (yeni),
                              ResumesTab.tsx ("Parse with AI" butonu eklendi)
frontend/src/pages/ProfilePage.tsx — Languages sekmesi eklendi
.env.example, backend/src/main/resources/application.yml — yeni OPENROUTER_* değişkenleri
docs/{API,ARCHITECTURE,DATABASE,DEVELOPMENT_LOG,CHALLENGES,PROJECT_STATUS}.md — güncellendi
```

## Karşılaşılan problemler
Bkz. [`docs/CHALLENGES.md`](../CHALLENGES.md) madde 17 (`.env` export sorunu — testler başta yanlışlıkla "her şey bozuldu" gibi göründü), 18 (`HttpClientErrorException.getHeaders()` → `getResponseHeaders()` API değişikliği), 19 (`force=true` yeniden ayrıştırma, gerçek bir ücretli çağrıdan sonra `500` ile patlıyordu — kapanış geçişinde bulundu/düzeltildi) ve 20 (`docker-compose.yml`'de eksik `OPENROUTER_*` env aktarımı).

## OpenRouter yapılandırması için gereken adımlar

**Kapanış geçişinde tamamlandı** — kullanıcı `.env`'e `OPENROUTER_API_KEY` ve `OPENROUTER_MODEL=google/gemini-3.1-flash-lite` değerlerini ekledi, gerçek bir çağrıyla doğrulandı (bkz. "Kapanış geçişi" bölümü). İsteğe bağlı, varsayılanları zaten `application.yml`'de olan diğer değişkenler değiştirilmedi: `OPENROUTER_TIMEOUT_SECONDS` (30), `OPENROUTER_MAX_RETRIES` (2), `OPENROUTER_MAX_INPUT_TOKENS` (4000), `OPENROUTER_MAX_OUTPUT_TOKENS` (2000), `OPENROUTER_RATE_LIMIT_PER_MINUTE` (10).

## Kapanış geçişi (2026-12-08, kullanıcı talebiyle, gerçek OpenRouter API ile canlı doğrulama)

Kullanıcı Sprint 3A'yı onaylayıp `.env` dosyasına gerçek `OPENROUTER_API_KEY` ve `OPENROUTER_MODEL` (`google/gemini-3.1-flash-lite`) değerlerini ekledi ve kapsamlı bir kapanış kontrol listesi talep etti ("en fazla 3 ücretli istek, retry dahil" sınırıyla). Yapılanlar:

1. **`.env` doğrulaması.** Anahtar değeri hiçbir zaman okunup gösterilmedi — yalnızca `grep '^OPENROUTER_API_KEY=.\+$'` ile varlık ve `wc -c` ile uzunluk kontrol edildi. İlk kontrolde dosyanın değişiklik zamanı (mtime) hiç değişmemiş olduğu, yani kullanıcının eklemeyi unutarak kaydetmediği fark edildi — kullanıcıya bildirilip tekrar kaydetmesi istendi; ikinci kontrolde `OPENROUTER_API_KEY` (73 karakter) ve `OPENROUTER_MODEL=google/gemini-3.1-flash-lite` doğrulandı.
2. **Gerçek bir yapılandırma eksikliği bulundu ve düzeltildi**: `docker-compose.yml`, Sprint 3A'da `application.yml`/`.env.example`'a eklenen 5 yeni değişkeni (`OPENROUTER_TIMEOUT_SECONDS`/`MAX_RETRIES`/`MAX_INPUT_TOKENS`/`MAX_OUTPUT_TOKENS`/`RATE_LIMIT_PER_MINUTE`) backend konteynerine hiç aktarmıyordu. Düzeltildi (bkz. CHALLENGES.md #20).
3. **Modelin yapılandırılmış JSON desteği ve veri politikası kontrol edildi** — OpenRouter'ın herkese açık, ücretsiz `/api/v1/models` ve `/models/{id}/endpoints` uç noktaları ile (hiçbir ücretli çağrı gerektirmez): `response_format`/`structured_outputs` destekleniyor, context 1.048.576 token, standart fiyat $0.25/M girdi, $1.50/M çıktı. Hesap düzeyindeki veri saklama/eğitim politikası (prompt loglama) bu API'lerden görünmüyor — bu, kullanıcının kendi OpenRouter hesabındaki `openrouter.ai/settings/privacy` ayarına bağlı; giriş yapılamadığı için kontrol edilemedi, kullanıcıya kontrol etmesi önerildi.
4. **Backend konteyneri yeniden build edilip** (`docker compose up -d --build backend`) yeni env değişkenlerinin ulaştığı `docker exec ... printenv` ile (yalnızca varlık/uzunluk/model adı gösterilerek, anahtar değeri hiç yazdırılmadan) doğrulandı.
5. **Kurgusal bir test CV'si ("Alex Testperson" — gerçek kullanıcı verisiyle hiçbir ilgisi yok) oluşturulup 3 gerçek, ücretli OpenRouter çağrısı yapıldı** (kullanıcının belirlediği üst sınıra tam uyularak):
   - **Çağrı 1** — ilk ayrıştırma: `SUCCESS`, 909 girdi + 583 çıktı token, 3.3s. Tüm 7 kategori doğru çıkarıldı; CV'de açıkça belirtilmeyen tarihler (ör. eğitim başlangıç/bitiş) **uydurulmadı**, `null` bırakıldı — kanıtsız üretim yapılmadığı canlı olarak teyit edildi.
   - **Çağrı 2** — `force=true` ile yeniden deneme: AI başarıyla yanıt verdi (909+583 token harcandı) ama backend bu sonucu kaydederken **gerçek bir hata ile `500` döndürdü** — bkz. CHALLENGES.md #19 (`cache_key` kısmi unique index'i, aynı transaction içinde delete+insert sırasında ihlal ediliyordu). Bu, ücretli bir isteğin sonucunun kaybolmasına neden oldu.
   - Hata hemen teşhis edilip düzeltildi (bul-ya-da-oluştur + yerinde güncelleme), mocklu bir regresyon testiyle doğrulandı, backend yeniden build edildi.
   - **Çağrı 3** (bütçedeki son çağrı) — aynı `force=true` senaryosu tekrar denendi: `SUCCESS`, 909 girdi + 563 çıktı token, aynı satır (`id=3`) yerinde güncellendi, çakışma yok.
   - **Toplam: 3/3 ücretli çağrı kullanıldı** (sınıra tam uyuldu, aşılmadı).
6. **Cache doğrulandı**: Çağrı 1'den hemen sonra `force` olmadan yapılan bir çağrı **0.13 saniyede**, loglarda hiçbir yeni OpenRouter isteği olmadan, birebir aynı sonucu (aynı `id`, aynı token sayıları) döndürdü — AI tekrar çağrılmadı.
7. **Onay/apply akışı canlı test edildi**: AI'nin önerdiği 7 kategoriden kasıtlı olarak yalnızca bir alt kümesi `apply` edildi (ör. `English` dili ve `Java`/`Spring Boot`/`PostgreSQL`/`React` teknik yetkinlikleri **bilinçli olarak dışarıda bırakıldı**) — yalnızca gönderilen öğeler (1 eğitim, 2 iş deneyimi, 1 sertifika, 1 yetkinlik, 1 proje, 1 dil) oluşturuldu; mevcut gerçek kayıtlar (`Spring Boot` yetkinliği `id=1`, `CareerPilot AI` projesi `id=1`) **hiçbir alanı değişmeden** kaldı (API yanıtlarıyla birebir karşılaştırılarak doğrulandı).
8. **Token tüketimi ve tahmini maliyet**: 3 çağrı toplamı **2727 girdi + 1729 çıktı = 4456 token**. OpenRouter'ın listelenen standart fiyatıyla (~$0.25/M girdi, ~$1.50/M çıktı): girdi ≈ $0.00068, çıktı ≈ $0.00259, **toplam tahmini maliyet ≈ $0.0033** (bir ABD senti bile değil). Gerçek faturalandırma OpenRouter'ın routing'ine (standart/flex/priority) bağlı olarak biraz farklı olabilir.
9. **Yalnızca bu geçişte oluşturulan test kayıtları temizlendi**: kurgusal CV (`resume id=7`, cascade ile `resume_parse_result` dahil), ondan `apply` ile oluşturulan education/work-experience/certificate/skill/language/project kayıtları, tamamı API üzerinden silindi. Temizlik sonrası tüm uç noktalar baseline ile **birebir** karşılaştırıldı (bkz. madde 7) — gerçek kullanıcı verisine (profil, Master CV `id=1`, `Spring Boot` yetkinliği, `CareerPilot AI` projesi) hiç dokunulmadı.
10. **Hassas veri kontrolü**: API anahtarı hem backend konteyner loglarında hem repodaki tüm dosyalarda arandı (`git grep`) — anahtar değeri hiçbir adımda ekrana/çıktıya yazdırılmadan, kabuk değişkeniyle `grep -F` karşılaştırması yapılarak "temiz"/"sızıntı var" sonucu üretildi. İkisinde de **sızıntı bulunamadı**. `.env` git tarafından izlenmiyor/stage'li değil (`.gitignore` ile doğrulandı).
11. **Regresyon testi eklendi**: `CvParsingModuleTest.forceReparseAfterSuccessfulCacheUpdatesTheSameRowInsteadOfConflicting` (53. test). Backend **53/53**, Frontend **9/9** (değişiklik yok, yeniden doğrulandı), `npx tsc -b` hatasız.
12. `CLAUDE.md` ("Açık kararlar" bölümü kapatıldı, model seçimi + canlı doğrulama sonucu "Onaylanan teknik kararlar"a taşındı), `docs/PROJECT_STATUS.md` ve bu rapor güncellendi.

### Kapanış geçişinde değişen dosyalar
```
backend/.../profile/CvParsingService.java   — force-reparse bug fix (bul-ya-da-güncelle)
backend/src/test/.../CvParsingModuleTest.java — yeni regresyon testi
docker-compose.yml                           — eksik 5 OPENROUTER_* env aktarımı eklendi
CLAUDE.md, docs/PROJECT_STATUS.md, docs/CHALLENGES.md, docs/DEVELOPMENT_LOG.md, bu rapor — güncellendi
```

## Onay bekleyen adımlar
Kapanış geçişindeki tüm maddeler tamamlandıktan sonra kullanıcının istediği yerel commit (`feat: implement AI infrastructure and CV parsing`) oluşturuldu. **Push veya deployment yapılmadı, Sprint 3B başlatılmadı** — bunlar ayrı bir onay gerektirir. Uygulama çalışır durumda bırakıldı (`docker compose ps` — 3/3 healthy, gerçek OpenRouter yapılandırmasıyla).
