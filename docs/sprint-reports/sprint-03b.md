# Sprint 3B Raporu — AI Job Compatibility Analysis (FR-04)

**Tarih:** 2026-12-08
**Süre:** ~1 oturum (Sprint 3A'nın devamı)

## Kabul kriterleri — durum

| Kriter | Durum | Kanıt |
|---|---|---|
| Gereksinim çıkarma: technical/experience/education/language/certification/soft-skill, mandatory/preferred/unspecified, kaynak kanıt | ✅ | `JobAnalysisPromptV1`, `Requirement` entity (`category`/`importance`/`sourceEvidence`) |
| İlanda belirtilmeyen seviye/koşul uydurulmaz | ✅ | Prompt talimatı ("minimumLevel ... MUST be null") + `Requirement.minimumLevel` nullable, hiçbir varsayılan değer atanmaz |
| Profil eşleştirme: Master CV + onaylı profil + portföy ile karşılaştırma | ✅ | `ProfileSnapshotBuilder` (Master CV metni + Skill/WorkExperience/Education/Certificate/Language/Project) |
| Matched/Partially Matched/Missing/Unverified + gerçek kanıt | ✅ | `RequirementMatchStatus`, her gereksinimde `sourceEvidence` (ilan) + `userEvidence` (profil) ayrı sütunlar |
| Kullanıcının kendi yetkinlik seviyesi değiştirilmez; proje deneyimi profesyonel deneyim sayılmaz; kanıtsız başarı üretilmez | ✅ | Prompt talimatı + backend `matchStatus=MISSING\|UNVERIFIED` için `userEvidence`'ı **her zaman** `null`'a zorlar (AI uymasa da) |
| Teknik puan AI değil backend hesaplar, ağırlıklar Mandatory=2/diğer=1, karşılanma Met=1/Partial=0.5/Missing=0 | ✅ | `TechnicalScoreCalculator` (saf, Spring'siz fonksiyon) — AI'nin önerdiği bir ağırlık/puan asla kullanılmaz |
| Unverified puan hesabından ayrı; Coverage Rate gösterilir; yeterli kanıt yoksa puan üretilmez | ✅ | `TechnicalScoreCalculatorTest.unverifiedSkillRequirementsAreExcluded...`, `.noScoreIsProducedWhenNoTechnicalRequirementCanBeEvaluated` |
| Zorunlu deneyim/eğitim/dil ayrı değerlendirilir (teknik puana karışmaz) | ✅ | `experienceEligibility`/`educationEligibility`/`languageEligibility` — `SKILL`/`CERTIFICATION`/`SOFT_SKILL` dışındaki kategoriler teknik puana hiç girmez |
| Teknik puanın işe alım garantisi olmadığı açıkça belirtilir | ✅ | `JobAnalysisResponse.disclaimer` (her yanıtta sabit metin) + frontend'de skor kartının altında gösterilir |
| Analiz PostgreSQL'de saklanır; ilan/CV/profil sürümüyle ilişkilendirilir; model/prompt versiyonu kaydedilir | ✅ | `V4__job_analysis_scoring.sql`, `JobAnalysis.resume`/`jobPosting`/`profileVersionHash`/`modelUsed`/`promptVersion` |
| Aynı girdilerle gereksiz API çağrısı yapılmaz | ✅ | `cacheKey` (ilan metni + profil özeti + model + prompt hash'i) — `JobAnalysisModuleTest.secondCallIsServedFromCache...` |
| Profil/ilan değişince eski analiz outdated işaretlenir | ✅ | `getLatest()` her çağrıda güncel cache key ile karşılaştırır — `JobAnalysisModuleTest.analysisIsMarkedOutdatedAfterTheProfileChanges` |
| Force re-analysis desteklenir | ✅ | `POST /api/jobs/{id}/analysis?force=true` |
| Sprint 3A'daki unique constraint/transaction hataları tekrarlanmaz | ✅ | `job_analysis.cache_key` baştan kısmi unique index (`WHERE status='SUCCESS'`) ile tasarlandı — bkz. `docs/DATABASE.md` Sprint 3B bölümü |
| Frontend: Analyze with AI, skor, coverage, mandatory/matched/partial/missing/unverified, eligibility, kanıtlar, tarih, re-analyze | ✅ | `JobAnalysisSection.tsx` (Job Detail sayfasına eklendi) |
| Sage & Sand + İngilizce arayüz + responsive + loading/empty/error | ✅ | Yalnızca mevcut token sınıfları (`Badge`'in `success`/`warning`/`destructive`/`outline` varyantları); `LoadingState`/`EmptyState` mevcut bileşenler |
| Sahte analiz/sabit puan gösterilmez | ✅ | Skor/coverage `null` olduğunda arayüz `—` gösterir, asla 0 veya rastgele bir sayı uydurmaz |
| Testler: başarılı çıkarma, doğru puanlama, zorunlu deneyim karşılanmaması, eksik/doğrulanamayan yetkinlik, yetersiz kanıt, bozuk JSON, cache+force, outdated, yetkisiz erişim | ✅ | `TechnicalScoreCalculatorTest` (8) + `JobAnalysisModuleTest` (8) — tüm senaryolar mock'lu AI ile |
| Gerçek API çağrısı yapılmadı | ✅ | Tüm testler `@MockitoBean OpenRouterClient`; canlı doğrulama ayrı onay bekliyor |
| Mevcut çalışan modüller değiştirilmedi | ✅ | Yalnızca yeni dosyalar + `JobDetailPage.tsx`'e tek satır ekleme + `RequirementCategory` enum'una 2 yeni değer |

## Test sonuçları (gerçek çıktı)

### Backend — `./mvnw test` (`set -a && source ../.env && set +a` ile)
```
Tests run: 1, Failures: 0, Errors: 0  -- com.careerpilot.CareerPilotBackendApplicationTests
Tests run: 1, Failures: 0, Errors: 0  -- com.careerpilot.job.JobNetworkCrossLinkTest
Tests run: 14, Failures: 0, Errors: 0 -- com.careerpilot.profile.ProfileModuleTest
Tests run: 4, Failures: 0, Errors: 0  -- com.careerpilot.ai.PiiRedactorTest
Tests run: 6, Failures: 0, Errors: 0  -- com.careerpilot.job.JobModuleTest
Tests run: 6, Failures: 0, Errors: 0  -- com.careerpilot.security.AuthControllerTest
Tests run: 7, Failures: 0, Errors: 0  -- com.careerpilot.ai.schema.CvExtractionValidatorTest
Tests run: 7, Failures: 0, Errors: 0  -- com.careerpilot.profile.CvParsingModuleTest
Tests run: 7, Failures: 0, Errors: 0  -- com.careerpilot.network.NetworkModuleTest
Tests run: 8, Failures: 0, Errors: 0  -- com.careerpilot.analysis.TechnicalScoreCalculatorTest   (yeni)
Tests run: 8, Failures: 0, Errors: 0  -- com.careerpilot.analysis.JobAnalysisModuleTest          (yeni)
```
**Toplam: 69/69 geçti** (Sprint 3A kapanışında 53/53 idi; +16 yeni test).

### Frontend — `vitest run`
```
Test Files  5 passed (5)
     Tests  13 passed (13)
```
(Sprint 3A'da 9/9 idi; +4 yeni test — `JobAnalysisSection.test.tsx`.) `npm run build` — başarılı (tip kontrolü dahil, `tsc -b` hatasız).

### Flyway
`V4__job_analysis_scoring.sql` yerel geliştirme veritabanına (`careerpilot`, port 5433) ve test veritabanına (`careerpilot_test`) uygulandı, `\d job_analysis`/`\d requirement` ile yeni sütun/constraint'ler doğrulandı.

## Puanlama formülünün doğrulanması (örnek)

`JobAnalysisModuleTest.successfulExtractionComputesCorrectlyWeightedTechnicalScoreAndSeparatesMandatoryExperience` ile uçtan uca doğrulanan örnek:
- Mandatory `Java` (SKILL, weight=2) → `MET` (katsayı 1) → katkı 2
- Preferred `Kubernetes` (SKILL, weight=1) → `MISSING` (katsayı 0) → katkı 0
- Mandatory `3+ years backend experience` (EXPERIENCE, weight=2) → `MISSING` — **teknik puana dahil edilmez**, yalnızca `experienceEligibility=MISSING` olarak ayrı raporlanır

Technical Match Score = 100 × 2 / (2+1) = **66.67**, Coverage Rate = **100.0** (2/2 teknik gereksinim değerlendirilebildi).

## Değişen/eklenen dosyalar (özet)

```
backend/src/main/resources/db/migration/V4__job_analysis_scoring.sql   (yeni, V1/V2/V3 değişmedi)
backend/.../analysis/      — AnalysisStatus, ScoringResult, TechnicalScoreCalculator, ProfileSnapshotBuilder,
                              JobAnalysisRepository, RequirementRepository, JobAnalysisService, JobAnalysisController,
                              dto/ (RequirementResponse, JobAnalysisResponse) — modülün ilk implementasyonu
                              JobAnalysis/Requirement entity'lerine yeni sütunlar, RequirementCategory +2 değer
backend/.../ai/prompt/      — JobAnalysisPromptV1 (yeni)
backend/.../ai/schema/      — JobRequirementExtractionResult, JobRequirementExtractionValidator (yeni)
backend/src/test/.../analysis/ — TechnicalScoreCalculatorTest, JobAnalysisModuleTest (yeni)
frontend/src/api/          — types.ts (genişletildi), jobAnalysis.ts (yeni)
frontend/src/features/job/ — JobAnalysisSection.tsx(+test) (yeni)
frontend/src/pages/JobDetailPage.tsx — <JobAnalysisSection/> eklendi (tek satır + import)
docs/{API,DATABASE,DEVELOPMENT_LOG,CHALLENGES,PROJECT_STATUS}.md, bu rapor — güncellendi
```

## Canlı Docker doğrulaması (mock olmayan, gerçek Docker stack üzerinde — AI çağrısı hariç)

`docker compose build backend frontend` ile imajlar yeniden oluşturulup `--force-recreate` ile ayağa kaldırıldı (bkz. CHALLENGES.md #22 — ilk denemede bozuk bir buildkit lease hatası nedeniyle imaj güncellenmedi, `docker buildx prune -f` ile düzeltildi). Flyway logu `V4` migration'ının gerçek Docker veritabanına uygulandığını doğruladı. Yerel olarak üretilen bir test JWT'siyle (kullanıcının gerçek şifresiyle hiçbir ilgisi yok — Sprint 1-3A'da kullanılan aynı yöntem, `APP_JWT_SECRET` ile imzalandı) tarayıcıda: geçici bir test ilanı oluşturuldu, Job Detail sayfasında yeni "AI Job Analysis" bölümünün boş durumu ("No AI analysis yet", "Analyze with AI" butonu) Sage & Sand stiliyle doğru render edildiği görsel olarak doğrulandı. **"Analyze with AI" butonuna hiç tıklanmadı** — gerçek bir OpenRouter çağrısı tetiklenmesini önlemek için (kullanıcı talebi: "Gerçek API çağrısı yapma"). Doğrulama için oluşturulan test ilanı sonrasında API üzerinden silindi.

## Karşılaşılan problemler
Bkz. [`docs/CHALLENGES.md`](../CHALLENGES.md) madde 21 (`@WithAnonymousUser` metod override'ının paylaşılan `@BeforeEach` kurulumunu da anonimleştirmesi) ve madde 22 (bozuk Docker buildkit lease hatası nedeniyle imajların sessizce güncellenmemesi).

## Bilinçli olarak yapılmayanlar / eksikler
- CV Optimizer (FR-09), Interview Preparation (FR-10), toplu/batch ilan analizi, roadmap/calendar/insights entegrasyonu talep edilmedi — Sprint 3B kapsamı yalnızca FR-04'tü.
- Subagent/paralel ajan kullanılmadı (kullanıcı talebiyle); yalnızca ilgili dosyalar incelendi, mevcut çalışan modüllerde refactoring yapılmadı.

## Kapanış geçişi (2026-12-08, kullanıcı talebiyle, gerçek OpenRouter API ile canlı doğrulama)

Kullanıcı Sprint 3B'yi onaylayıp FR-04'ün gerçek bir OpenRouter çağrısıyla doğrulanmasını istedi ("en fazla 3 ücretli çağrı, retry dahil" sınırıyla — Sprint 3A kapanışıyla aynı desen). Tamamen izole, kurgusal veriyle yapıldı. Yapılanlar:

1. **`.env` doğrulaması** (değer hiç okunmadı/gösterilmedi, yalnızca uzunluk kontrolü): `OPENROUTER_API_KEY` (73 karakter) ve `OPENROUTER_MODEL=google/gemini-3.1-flash-lite` zaten Sprint 3A'dan beri doluydu; `docker exec careerpilot-backend printenv`'de de (yalnızca varlık/model adı gösterilerek) doğrulandı.
2. **İzole, kurgusal test verisi oluşturuldu** — gerçek kullanıcı verisine (profil adı "Meral Ateş", hedef pozisyon, `Spring Boot` yetkinliği, `CareerPilot AI` projesi, orijinal Master CV `id=1`) **hiç dokunulmadı**:
   - Yeni bir Master CV (`resume id=8`, `version=2` — en yüksek versiyon olduğu için analiz bunu kullandı): kurgusal aday "Jordan Rivers", 4 yıllık Java/Spring Boot deneyimi, Bilgisayar Mühendisliği lisansı, İngilizce C1, iletişim/mentorluk notu.
   - Kurgusal bir iş ilanı (`job_posting id=4`, "TestCorp Zeta — Senior Backend Engineer"): 3 zorunlu (6+ yıl Java deneyimi, Lisans derecesi, İngilizce C1), 2 tercih sebebi (Kubernetes, AWS sertifikası), 1 belirtilmemiş önem (iletişim/takım çalışması) gereksinimi — kasıtlı olarak PARTIAL/MET/MISSING karışımı üretecek şekilde tasarlandı.
3. **Çağrı 1** (`force=false`, ilk analiz): `200 SUCCESS`, 1099 girdi + 719 çıktı token, ~7.2s. 7 gereksinim çıkarıldı (3 zorunlu deneyim/eğitim/dil + Spring Boot zorunlu + Kubernetes/AWS tercih + iletişim). **Tüm 7 `sourceEvidence` alanı ilan metninin birebir alt dizesi olarak doğrulandı** (python ile programatik kontrol — hiçbiri uydurulmadı). Yalnızca ilanda açıkça sayı/seviye belirtilen 3 gereksinimde (`6+ years`, `Bachelor degree`, `C1`) `minimumLevel` doluydu, diğer 4'ünde doğru şekilde `null`.
4. **Technical Match Score bağımsız olarak elle (ayrı bir Python betiğiyle, backend kodundan habersiz) yeniden hesaplandı**: `SKILL`/`CERTIFICATION`/`SOFT_SKILL` kategorilerinden 4 gereksinim (Spring Boot MET×2, Kubernetes MISSING×1, AWS cert MISSING×1, iletişim MET×1) → ağırlıklı toplam 3/5 → **%60.0** — API'nin döndürdüğü `technicalScore: 60.0` ile **birebir eşleşti**. Coverage Rate: 4/4 değerlendirilebilir (`UNVERIFIED` yok) → **%100.0**, API ile eşleşti. `EXPERIENCE`/`EDUCATION`/`LANGUAGE` kategorilerinin bu hesaba hiç girmediği doğrulandı — bunlar yerine `experienceEligibility=PARTIAL` (6 yıl istenirken 4 yıl var), `educationEligibility=MET`, `languageEligibility=MET` olarak **ayrı** raporlandı.
5. **Cache doğrulandı** (ücretsiz): `force` olmadan yapılan bir sonraki çağrı **0.25 saniyede**, backend loglarında ikinci bir `com.careerpilot.ai.usage` satırı oluşmadan, birebir aynı sonucu döndürdü.
6. **Çağrı 2** (`force=true`, girdiler değişmeden — Sprint 3A'nın cache-constraint hatasının burada tekrarlanmadığını canlı doğrulamak için): `200 SUCCESS`, 1099 girdi + 818 çıktı token. **Aynı `job_analysis.id=1` satırı yerinde güncellendi** (satır sayısı hâlâ 1), eski 7 `Requirement` satırı (id 1-7) silinip yeni 8 tanesi (id 8-15, model bu kez "Java"yı ayrı bir SKILL olarak da çıkardı) sorunsuz eklendi — **hiçbir unique constraint/transaction hatası oluşmadı**. Yeniden elle hesaplanan puan (%71.43) API'yle yine birebir eşleşti.
7. **Outdated mekanizması doğrulandı** (ücretsiz): Kurgusal profile yeni bir test yetkinliği (`skill id=3`, "Istio (fictional test skill)") eklendi → `GET /api/jobs/4/analysis` (AI çağrısı yapmadan, yalnızca güncel/saklı cache key karşılaştırmasıyla) `outdated: true` döndürdü (backend loglarında hâlâ yalnızca 2 AI çağrısı olduğu doğrulandı — bu adım hiç AI çağırmadı).
8. **Çağrı 3** (`force` gerekmeden, profil değiştiği için cache doğal olarak geçersizleşti): `200 SUCCESS`, 1116 girdi + 723 çıktı token. **Yeni bir `job_analysis.id=2` satırı oluşturuldu** (eski `id=1` satırı silinmedi, `outdated=true` olarak geçmişte kalmaya devam etti — "eski analiz geçmişte saklanır" tasarımı canlı doğrulandı), yeni satır `outdated=false`. Elle hesaplanan puan (%60.0) yine API ile eşleşti.
9. **Frontend'de gerçek sonuç görsel olarak doğrulandı**: yerel test JWT'siyle tarayıcıda Job Detail sayfası açıldı — Technical Match Score (%60), Coverage Rate (%100), Experience/Education/Language eligibility kartları (PARTIAL/MET/MET), Mandatory Requirements, Matched Skills (2), Partially Matched Skills (0), Missing Skills (2, ilan kanıtı alıntılarıyla), Unverified Requirements (0, doğru boş-durum metniyle), analiz tarihi+model+prompt versiyonu — **hepsi API yanıtıyla birebir eşleşti**. "Analyze with AI"/"Re-analyze" butonlarına hiç tıklanmadı (yalnızca `curl` ile tetiklenen 3 çağrı sayıldı).
10. **Toplam: tam 3/3 ücretli çağrı kullanıldı** (hiçbir retry gerekmedi, üçü de ilk denemede başarılı oldu) — sınıra tam uyuldu, aşılmadı.
11. **Token tüketimi ve tahmini maliyet**: 3 çağrı toplamı **3314 girdi + 2260 çıktı = 5574 token**. `google/gemini-3.1-flash-lite` fiyatıyla (~$0.25/M girdi, ~$1.50/M çıktı — Sprint 3A'da doğrulanan aynı fiyatlandırma): girdi ≈ $0.00083, çıktı ≈ $0.00339, **toplam tahmini maliyet ≈ $0.0042** (bir ABD senti bile değil).
12. **Yalnızca bu geçişte oluşturulan test verisi temizlendi**: kurgusal iş ilanı (`id=4`, cascade ile 2 `job_analysis` + 15 `requirement` satırı dahil), kurgusal yetkinlik (`id=3`), kurgusal Master CV (`resume id=8`) — tamamı API üzerinden silindi. Temizlik sonrası `user_profile`/`skill`/`project`/`resume` tablolarındaki gerçek kayıtlar baseline ile **satır satır diff'lenerek** birebir aynı olduğu doğrulandı; `job_posting`/`job_analysis`/`requirement` tabloları yeniden **boş**.
13. **Hassas veri kontrolü**: API anahtarı hem `docker logs careerpilot-backend` çıktısında hem `git grep` ile tüm repo dosyalarında arandı (anahtar değeri hiç ekrana yazdırılmadan, kabuk değişkeniyle karşılaştırma yapılarak) — **sızıntı bulunamadı**. `.env` hâlâ `.gitignore` ile izleniyor, stage'li değil.
14. **Regresyon**: Backend **69/69**, Frontend **13/13** (ikisi de değişmedi, yeniden doğrulandı), `npm run build` hatasız.
15. Bu rapor + `docs/PROJECT_STATUS.md` güncellendi. Yerel commit (`feat: implement AI job compatibility analysis and deterministic scoring`) kullanıcı onayıyla oluşturuldu.

### Bu geçişte Sprint 3A'nın aksine hiçbir yeni hata bulunmadı
Sprint 3A'nın kapanış geçişinde gerçek bir API çağrısı bir production hatası (cache-constraint çakışması) ortaya çıkarmıştı. Bu kez **V4 migration'ı baştan kısmi unique index ile tasarlandığı ve delete→update→insert sırası bilinçli olarak uygulandığı için** (bkz. yukarıdaki "Backend" bölümü ve CHALLENGES.md #19'un ders kısmı), force re-analysis canlı ortamda da hiçbir hataya yol açmadan ilk denemede çalıştı — önceki sprint'teki dersin doğru uygulandığının somut kanıtı.

## Onay bekleyen adımlar
Yerel commit oluşturuldu. **Push veya deployment yapılmadı, Sprint 3C başlatılmadı** — bunlar ayrı bir onay gerektirir. Uygulama çalışır durumda bırakıldı (`docker compose ps` — 3/3, gerçek OpenRouter yapılandırmasıyla, test verisi temizlenmiş durumda).
