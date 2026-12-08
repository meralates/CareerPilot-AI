# Sprint 3C Raporu — AI CV Optimizer (FR-09) & Interview Preparation (FR-10)

**Tarih:** 2026-12-08
**Süre:** ~1 oturum (Sprint 3B'nin devamı)

## Kabul kriterleri — durum

### FR-09 | AI CV Optimizer

| Kriter | Durum | Kanıt |
|---|---|---|
| İlan + göndermeyi planlanan Application CV seçilir/yüklenir | ✅ | `CvOptimizerSection.tsx` — mevcut `APPLICATION` tipi Resume'lardan seçim veya `resumeApi.upload('APPLICATION', ...)` ile yeni yükleme |
| Missing/weak emphasis, skill/project to highlight, unnecessary content, wording improvement, prioritized recommendations | ✅ | `RecommendationCategory` (5 değer) + her önerinin `priority` alanı (öncelik sıralaması frontend'de buna göre yapılır — ayrı bir "prioritized" liste açılmadı, aynı listenin önceliğe göre sıralanmış hali) |
| Her öneride mevcut ifade, önerilen ifade (uygunsa), gerekçe, öncelik, kanıt | ✅ | `RecommendationResponse(category, title, currentPhrasing, suggestedPhrasing, rationale, priority, evidence)` |
| CV'de yazmayan ama doğrulanmış profil/portföyde olan deneyimler önerilebilir | ✅ | `SKILL_TO_HIGHLIGHT`/`PROJECT_TO_HIGHLIGHT` — `currentPhrasing=null` olabilir, `evidence` profil özetinden gelir |
| Gerçek olmayan deneyim/başarı/metrik/yetkinlik üretilmez | ✅ | Prompt talimatı + **backend'de zorunlu kılınan kural**: `SKILL_TO_HIGHLIGHT`/`PROJECT_TO_HIGHLIGHT` gerçek `evidence` taşımadıkça tamamen elenir (AI uymasa da) — bkz. `CvOptimizationService.toRecommendation` |
| CV otomatik değiştirilmez | ✅ | Hiçbir uç nokta CV'nin `extractedText`'ini yazmaz; yalnızca ayrı bir `Preparation` kaydı okunur/döner |
| ATS garantisi veya kanıtsız ATS puanı verilmez | ✅ | Ne prompt ne response hiçbir ATS puanı/geçiş garantisi alanı içerir; `disclaimer` bunu açıkça belirtir |
| CV tasarım editörü / otomatik PDF oluşturucu yok | ✅ | Kapsam dışı — hiç geliştirilmedi |

### FR-10 | Interview Preparation

| Kriter | Durum | Kanıt |
|---|---|---|
| İlan + mevcut Job Analysis + doğrulanmış profil/portföyden kişiselleştirilmiş rehber | ✅ | `InterviewPreparationService.analyze()` — profil özeti + (varsa) en son `JobAnalysis`'in MISSING/PARTIAL gereksinimleri prompt'a bağlam olarak geçilir |
| Topic, subtopics, priority, reason, key points, relevant projects, skill gap | ✅ | `StudyTopicResponse(topic, subtopics, priority, reason, keyPoints, relevantProjects, skillGap)` |
| Eksik/kısmen karşılanan teknik gereksinimlere odaklanır | ✅ | Prompt talimatı: "Give HIGH priority to topics tied to requirements marked MISSING or PARTIAL in the known gaps list" |
| Hazırlık kaydedilir, tekrar açılabilir | ✅ | `Preparation` (type=`INTERVIEW_GUIDE`), `GET /api/jobs/{jobId}/interview-preparation` |
| Soru bankası/cevap puanlama/canlı simülasyon kapsam dışı | ✅ | Hiç geliştirilmedi; prompt ve `disclaimer` bunu açıkça belirtir |

### Ortak (persistence/cache/frontend/testing)

| Kriter | Durum | Kanıt |
|---|---|---|
| Mevcut `Preparation` entity/veri modeli incelenip gerekli değişiklik yeni migration ile yapıldı | ✅ | `V5__cv_optimization_and_interview_prep.sql` — V1-V4 değişmedi, bkz. `docs/DATABASE.md` |
| CV Optimizer ve Interview Preparation sonuçları bağımsız saklanır | ✅ | Aynı `preparation` tablosu, `type` ile ayrılır (CV_SUGGESTION/INTERVIEW_GUIDE); içerikleri birbirinden tamamen bağımsız JSON'dur |
| İlan, profil, analiz, CV sürümüyle ilişkilendirme | ✅ | `job_posting_id` (zorunlu), `job_analysis_id`/`resume_id` (opsiyonel, `SET NULL`) |
| Model ve prompt versiyonu kaydedilir | ✅ | `model_used`/`prompt_version` sütunları, her iki yanıtta da döner |
| Aynı girdilerle tekrar API maliyeti oluşturulmaz | ✅ | `cache_key` (ilan/CV/profil/model/prompt hash'i) — regresyon testleriyle doğrulandı |
| Outdated ve force re-analysis desteklenir | ✅ | `getLatest()` güncel cache key ile karşılaştırır; `?force=true` önbelleği atlar |
| Önceki cache constraint hatalarına karşı regresyon testleri | ✅ | `CvOptimizationModuleTest`/`InterviewPreparationModuleTest`'teki `secondCallIsServedFromCacheAndForceReanalysisUpdatesTheSameRowInPlace` — force re-analysis'in aynı satırı güncellediğini, `uq_preparation_cache_key`'i hiç ihlal etmediğini doğrular |
| Job Detail + Career Development'ta erişilebilir | ✅ | `JobDetailPage.tsx`'e iki yeni bölüm eklendi; `CareerDevelopmentPage.tsx`'e bir iş ilanı seçici + aynı iki bölüm eklendi (bileşenler yeniden kullanıldı, kod tekrarı yok) |
| CV seçme/yükleme, Generate aksiyonları, öncelik bazlı kartlar, kanıtlar, kayıtlı sonuçları yeniden görüntüleme, loading/empty/error/outdated | ✅ | `CvOptimizerSection.tsx`, `InterviewPreparationSection.tsx` |
| Sage & Sand + İngilizce arayüz + responsive | ✅ | Yalnızca mevcut token sınıfları (`Badge`'in `destructive`/`warning`/`outline` varyantları `HIGH`/`MEDIUM`/`LOW` önceliği için kullanıldı); ham renk değeri yok |
| Mock AI ile JSON doğrulama, cache, veri ilişkileri, hatalı yanıt, yetkisiz erişim, kanıtsız önerilerin reddi test edildi | ✅ | `CvOptimizationModuleTest` (6), `InterviewPreparationModuleTest` (6) — tümü `@MockitoBean OpenRouterClient` |
| Gerçek OpenRouter çağrısı yapılmadı | ✅ | Tüm testler mock'lu; canlı doğrulama ayrı onay bekliyor |
| Mevcut kullanıcı verileri korundu | ✅ | Docker doğrulaması öncesi/sonrası `user_profile`/`resume`/`skill`/`project` satır sayıları birebir aynı (1/1/1/1) |

## Mimari kararlar

- **Tek tablo, iki tür.** Yeni bir `cv_optimization`/`interview_preparation` tablo çifti yerine, Sprint 1'den beri var olan (ama hiç kullanılmayan) `preparation` tablosu genişletildi — kullanıcı talimatının kendisi de bunu işaret ediyordu ("Mevcut Preparation entity ve veri modelini incele"). Doğrulanmış öneri/konu listeleri, `resume_parse_result.extracted_data` ile aynı desenle, JSON olarak `content` sütununda saklanır — bu listeler asla bağımsız sorgulanmadığı için ayrı bir alt tablo açmak gereksiz mühendislik karmaşıklığı olurdu.
- **Backend-zorunlu kanıt kuralı, Job Analysis'teki ile aynı güven modeli.** `JobAnalysisService` bir `matchStatus=MISSING|UNVERIFIED` gereksinimde `userEvidence`'ı AI ne döndürürse döndürsün `null`'a zorluyordu; burada aynı felsefeyle `CvOptimizationService.toRecommendation()`, "CV'de olmayan içerik öner" kategorilerini (`SKILL_TO_HIGHLIGHT`/`PROJECT_TO_HIGHLIGHT`) gerçek bir `evidence` olmadan tamamen eler. Prompt'a güvenmek yerine backend'de ikinci bir savunma katmanı.
- **Job Analysis'ten opsiyonel bağlam aktarımı.** Her iki yeni servis de, varsa bu ilan için en son başarılı `JobAnalysis`'in MISSING/PARTIAL gereksinimlerini bir "known gaps" özeti olarak prompt'a ekliyor (`buildGapsSummary()`) — FR-10'un "eksik ve kısmen karşılanan teknik gereksinimlere odaklan" talebini doğrudan karşılıyor, FR-09'da da önerilerin önceliklendirilmesine yardımcı oluyor. Analiz yoksa ("No prior AI job analysis is available") sorunsuz çalışır — zorunlu bağımlılık değil.
- **V5 migration, V4'ün dersini baştan uyguladı.** `preparation.cache_key` hiçbir ara adımda tam `UNIQUE` olarak denenmedi — doğrudan Sprint 3A'nın hatasından (`docs/CHALLENGES.md` #19) öğrenilen kısmi unique index deseni (`WHERE status='SUCCESS'`) kullanıldı. Bu yüzden bu sprintte **hiçbir yeni teknik sorun/hata bulunmadı** — `docs/CHALLENGES.md`'ye yeni bir madde eklenmedi.

## Test sonuçları (gerçek çıktı)

### Backend — `./mvnw test` (`set -a && source ../.env && set +a` ile)
```
Tests run: 4, Failures: 0, Errors: 0  -- com.careerpilot.ai.PiiRedactorTest
Tests run: 6, Failures: 0, Errors: 0  -- com.careerpilot.analysis.CvOptimizationModuleTest         (yeni)
Tests run: 7, Failures: 0, Errors: 0  -- com.careerpilot.ai.schema.CvExtractionValidatorTest
Tests run: 1, Failures: 0, Errors: 0  -- com.careerpilot.CareerPilotBackendApplicationTests
Tests run: 6, Failures: 0, Errors: 0  -- com.careerpilot.job.JobModuleTest
Tests run: 8, Failures: 0, Errors: 0  -- com.careerpilot.analysis.JobAnalysisModuleTest
Tests run: 14, Failures: 0, Errors: 0 -- com.careerpilot.profile.ProfileModuleTest
Tests run: 8, Failures: 0, Errors: 0  -- com.careerpilot.analysis.TechnicalScoreCalculatorTest
Tests run: 7, Failures: 0, Errors: 0  -- com.careerpilot.network.NetworkModuleTest
Tests run: 6, Failures: 0, Errors: 0  -- com.careerpilot.analysis.InterviewPreparationModuleTest   (yeni)
Tests run: 1, Failures: 0, Errors: 0  -- com.careerpilot.job.JobNetworkCrossLinkTest
Tests run: 6, Failures: 0, Errors: 0  -- com.careerpilot.security.AuthControllerTest
Tests run: 7, Failures: 0, Errors: 0  -- com.careerpilot.profile.CvParsingModuleTest
```
**Toplam: 81/81 geçti** (Sprint 3B'de 69/69 idi; +12 yeni test).

### Frontend — `vitest run`
```
Test Files  7 passed (7)
     Tests  22 passed (22)
```
(Sprint 3B'de 13/13 idi; +9 yeni test — `CvOptimizerSection.test.tsx` (5), `InterviewPreparationSection.test.tsx` (4).) `npm run build` — başarılı (tip kontrolü dahil, `tsc -b` hatasız).

### Flyway
`V5__cv_optimization_and_interview_prep.sql` hem test veritabanına (`careerpilot_test`, testler sırasında otomatik) hem gerçek Docker geliştirme veritabanına (`careerpilot`, port 5433) uygulandı; backend log'u `Successfully applied 1 migration to schema "public", now at version v5` ile doğruladı.

## Kanıtsız öneri reddinin doğrulanması (örnek)

`CvOptimizationModuleTest.fabricatedSkillWithoutEvidenceIsDroppedWhileGroundedRecommendationsSurvive`: mock AI yanıtı 3 öneri döndürüyor — (1) `evidence` dolu bir `SKILL_TO_HIGHLIGHT`, (2) `evidence=null` olan **kurgusal, uydurma** bir `SKILL_TO_HIGHLIGHT` ("Expert in Rust"), (3) `currentPhrasing` dolu bir `WORDING_IMPROVEMENT`. Backend yanıtında yalnızca **2** öneri kalıyor — (2) numaralı, kanıtsız olan öneri backend tarafından sessizce elendi, API yanıtına hiç girmedi.

## Değişen/eklenen dosyalar (özet)

```
backend/src/main/resources/db/migration/V5__cv_optimization_and_interview_prep.sql   (yeni, V1-V4 değişmedi)
backend/.../analysis/      — RecommendationCategory, Priority (yeni enum'lar)
                              CvOptimizationService, InterviewPreparationService, CvOptimizationController,
                              InterviewPreparationController, PreparationRepository (yeni)
                              dto/ (RecommendationResponse, CvOptimizationResponse, StudyTopicResponse,
                              InterviewPreparationResponse) — yeni
                              Preparation entity'sine cache/status/outdated/token sütunları
backend/.../ai/prompt/      — CvOptimizationPromptV1, InterviewPreparationPromptV1 (yeni)
backend/.../ai/schema/      — CvOptimizationExtractionResult/Validator, InterviewPreparationExtractionResult/Validator (yeni)
backend/src/test/.../analysis/ — CvOptimizationModuleTest, InterviewPreparationModuleTest (yeni)
frontend/src/api/          — types.ts (genişletildi), cvOptimization.ts, interviewPreparation.ts (yeni)
frontend/src/features/job/ — CvOptimizerSection.tsx(+test), InterviewPreparationSection.tsx(+test) (yeni)
frontend/src/pages/JobDetailPage.tsx — iki yeni bölüm eklendi
frontend/src/pages/CareerDevelopmentPage.tsx — iş ilanı seçici + iki bölüm eklendi (yeniden tasarlandı)
docs/{API,DATABASE,DEVELOPMENT_LOG,PROJECT_STATUS}.md, bu rapor — güncellendi
```

## Canlı Docker doğrulaması (mock olmayan, gerçek Docker stack üzerinde — AI çağrısı hariç)

`docker compose build backend frontend` ile imajlar sorunsuz yeniden oluşturuldu (bu kez CHALLENGES.md #22'deki buildkit lease hatası **tekrarlanmadı**), `docker compose up -d` ile ayağa kaldırıldı. Backend log'u `V5` migration'ının gerçek Docker veritabanına (önceki durum: V4) uygulandığını ve uygulamanın hatasız başladığını doğruladı. Migration öncesi/sonrası gerçek kullanıcı verisi (`user_profile`/`resume`/`skill`/`project` satır sayıları: 1/1/1/1) **değişmeden** korundu.

Yerel olarak üretilen bir test JWT'siyle (kullanıcının gerçek şifresiyle hiçbir ilgisi yok — Sprint 1'den beri kullanılan aynı yöntem, `APP_JWT_SECRET` ile imzalandı) tarayıcıda:
- Geçici bir test ilanı (`POST /api/jobs`) oluşturuldu.
- Job Detail sayfasında yeni "AI CV Optimizer" bölümünün boş durumu ("No Application CV yet", "Upload Application CV" butonu) ve "Interview Preparation" bölümünün boş durumu ("No interview preparation yet", "Generate Interview Preparation" butonu) Sage & Sand stiliyle doğru render edildiği görsel olarak doğrulandı.
- Career Development sayfasında yeni "AI Interview & CV Assistant" bölümü, iş ilanı seçiciyle birlikte doğrulandı — test ilanı seçildiğinde aynı iki bölüm (bağımsız state ile) orada da doğru render edildi; gerçek `Spring Boot` yetkinlik kaydının sayfanın geri kalanında değişmeden göründüğü teyit edildi.
- Ağ istekleri incelendi: `GET .../cv-optimization`/`GET .../interview-preparation` beklenen `404`'ü döndü, frontend bunu doğru şekilde boş duruma çevirdi.
- **Hiçbir "Generate"/"Upload"/"Analyze" butonuna tıklanmadı** — gerçek bir OpenRouter çağrısı tetiklenmesini önlemek için (kullanıcı talebi: "Gerçek OpenRouter çağrısı yapma").
- Doğrulama için oluşturulan test ilanı sonrasında API üzerinden silindi (`job_posting`/`preparation` tabloları yeniden boş).

## Karşılaşılan problemler (ilk geçiş)
Bu sprintin ilk (mock-only) geçişinde yeni bir teknik sorun/hata bulunmadı (bkz. yukarıdaki "Mimari kararlar" bölümü: V4'ün dersi V5'e baştan uygulandı). Kapanış geçişinde (gerçek API ile) bir tane bulundu — bkz. aşağıdaki "Kapanış geçişi" bölümü.

## Bilinçli olarak yapılmayanlar / eksikler
- AI Cover Letter (opsiyonel özellik, teslim kriteri değil) — bu sprintte talep edilmedi.
- Toplu/batch ilan analizi, roadmap/calendar/insights entegrasyonu — Sprint 3C talebi yalnızca FR-09/FR-10'u kapsıyordu.
- Subagent/paralel ajan kullanılmadı (kullanıcı talebiyle); yalnızca ilgili dosyalar incelendi, mevcut çalışan modüllerde refactoring yapılmadı, global Docker prune çalıştırılmadı.

## Kapanış geçişi (2026-12-08, kullanıcı talebiyle, gerçek OpenRouter API ile canlı doğrulama)

Kullanıcı Sprint 3C'yi onaylayıp FR-09/FR-10'un gerçek bir OpenRouter çağrısıyla doğrulanmasını istedi — **ancak bu kez ek bir kısıtlama ile: gerçek kişisel veri (profil/CV/skill/proje) hiçbir şekilde OpenRouter'a gönderilmeyecek veya değiştirilmeyecekti.** Bu, önceki sprintlerin tekniğinden (gerçek profile fictional ek kayıtlar eklemek) farklı bir yaklaşım gerektirdi, çünkü `ProfileSnapshotBuilder` tek-kullanıcılı mimari gereği profildeki **tüm** Skill/Project kayıtlarını (hangi CV/versiyon kullanılırsa kullanılsın) koşulsuz olarak AI'ye gönderiyor — gerçek "Spring Boot" yetkinliği ve "CareerPilot AI" projesi, yeni fictional kayıtlarla birlikte karışacaktı. Kullanıcıyla bu mimari kısıtlama netleştirildikten sonra kullanıcı, **tamamen izole, geçici bir PostgreSQL test veritabanı** talep etti. Yapılanlar:

1. **İzolasyon mimarisi kuruldu** (production kod/mimari hiç değiştirilmeden): zaten çalışan, güvenilir `careerpilot-postgres` container'ında yeni, boş bir veritabanı açıldı (`CREATE DATABASE careerpilot_e2e_verification`) — gerçek `careerpilot` veritabanından tamamen ayrı. Bu veritabanına + ayrı bir porta (8081) işaret eden, Docker **dışında** yerel bir `./mvnw spring-boot:run` örneği başlatıldı (gerçek `OPENROUTER_API_KEY`/`MODEL` ile, ama ayrı bir `RESUME_STORAGE_DIR`). Flyway sıfırdan **V1→V5'in tamamını** hatasız uyguladı. Çalışan 3 Docker servisi (`careerpilot-postgres`/`-backend`/`-frontend`) ve gerçek `careerpilot` veritabanı bu işlem boyunca **hiç dokunulmadan** çalışmaya devam etti.
2. **Baştan sona kurgusal veri oluşturuldu**: aday "Priya Chen" — fictional Master CV (v1) + Application CV (v1, bilinçli olarak zayıf: Kubernetes deneyimi CV'de hiç geçmiyor ama profilde var, belirsiz/düz bir cümle — "Did stuff with databases...", alakasız bir ilgi alanı — "chess tournaments"), fictional Skill ("Kubernetes", seviye 4/5, production kanıtı notlarda), fictional Project ("Order Fulfillment Service", Kubernetes ile ilişkilendirilmiş), fictional iş ilanı ("Senior Backend Engineer @ Nimbus Cloud Systems" — 3 zorunlu: 5+ yıl Java, lisans derecesi, Kubernetes production deneyimi; 2 tercih sebebi: AWS sertifikası, takım liderliği).
3. **Çağrı öncesi payload doğrulaması**: Çağrılardan önce profil/resume/skill/project/iş ilanı tablolarının tam içeriği sorgulanıp gözden geçirildi — her satırın kurgusal olduğu (gerçek "Meral Ateş"/"Spring Boot"/"CareerPilot AI" ile hiçbir ortak değer olmadığı) teyit edildi. Veritabanı bu profil için sıfırdan oluşturulduğundan, gerçek veriye yapısal olarak erişim imkânı da yoktu.
4. **Çağrı 1** (CV Optimizer, `force=false`): `200 SUCCESS`, 1347 girdi + 542 çıktı token, ~4.1s. 4 öneri üretildi — `MISSING_WEAK_EMPHASIS` (Kubernetes vurgusu, kanıt: Skill notu), `SKILL_TO_HIGHLIGHT` (Kubernetes'i beceri listesine ekle, kanıt: Skill kaydı), `WORDING_IMPROVEMENT` (belirsiz cümleyi Master CV'deki daha net ifadeyle güçlendir — **yeni bir metrik/başarı uydurulmadan**, yalnızca zaten var olan gerçek/kurgusal bilgi yeniden ifade edildi), `UNNECESSARY_CONTENT` (satranç ilgi alanını kaldır). **Dört kategorinin tamamında** (yalnızca SKILL/PROJECT_TO_HIGHLIGHT değil) her önerinin ya `currentPhrasing` (CV'den alıntı) ya `evidence` (profilden alıntı) taşıdığı doğrulandı — hiçbiri kanıtsız değildi.
5. **Çağrı 2** (Interview Preparation, `force=false`): `200 SUCCESS`, 960 girdi + 607 çıktı token, ~8.2s. 4 konu üretildi — "Years of Experience" (HIGH, 3 yıl vs 5+ yıl gap'ine doğru şekilde bağlı), "Kubernetes Production Experience" (gerçek `relevantProjects: ["Order Fulfillment Service"]` ile — **uydurma proje adı yok**), "Leadership and Mentorship" (tercih sebebi gap'ine bağlı), "Cloud Infrastructure" (AWS sertifikası gap'ine bağlı). Soru bankası, cevap puanlama veya simülasyon içeriği **hiç üretilmedi** — yalnızca konu/alt konu/odak noktası formatında.
6. **Cache doğrulandı** (ücretsiz, 4 ayrı istek): `force` olmadan yapılan sonraki `GET`/`POST` çağrıları **~0.05-0.12 saniyede**, aynı `id`/`inputTokens` ile, hiçbir yeni OpenRouter isteği yapmadan (backend log'unda `com.careerpilot.ai.usage` satırı oluşmadan) döndü.
7. **Outdated mekanizması tetiklendi** (ücretsiz, 2 free DB yazma + 2 free GET): fictional profile yeni bir sertifika ("AWS Certified Solutions Architect - Associate") eklendi + Application CV metnine bir cümle eklendi ("Informally mentored two new hires") → her iki `GET` de (hiç AI çağırmadan, yalnızca güncel/saklı cache key karşılaştırmasıyla) `outdated: true` döndürdü.
8. **Çağrı 3** (CV Optimizer, `force=true`, güncellenmiş girdilerle): `200 SUCCESS`, 1385 girdi + 552 çıktı token. **Yeni bir `preparation.id=3` satırı oluşturuldu** (eski `id=1` satırı silinmedi, `outdated=true` olarak geçmişte kaldı — "eski sonuç silinmez, yalnızca outdated işaretlenir" tasarımı canlı doğrulandı). Yeni öneri listesi doğru şekilde yeni sertifikayı yansıttı: `SKILL_TO_HIGHLIGHT` → "Highlight AWS Certification", kanıt olarak gerçek (kurgusal) Certificate kaydından alıntı.
9. **Çağrı 4** (Interview Preparation, `force=true`): `200 SUCCESS`, 988 girdi + 611 çıktı token. **Yeni bir `preparation.id=4` satırı oluşturuldu.** "AWS Cloud Proficiency" konusunun `skillGap` alanı önceki `"Missing AWS certification."`'dan **`null`'a döndü** ve `reason`/`keyPoints` yeni sertifikadan bahseder hale geldi — force re-analysis'in güncel profil durumunu doğru yakaladığının net bir kanıtı.
10. **Toplam: tam 4/4 ücretli çağrı kullanıldı, hiç retry gerekmedi** (backend `com.careerpilot.ai.usage` log'unda 4/4 `result=SUCCESS`, hiç `result=FAILURE` yok) — kullanıcının belirlediği sınıra tam uyuldu.
11. **Token tüketimi ve tahmini maliyet**: 4 çağrı toplamı **6992 token** (4680 girdi + 2312 çıktı). `google/gemini-3.1-flash-lite` için OpenRouter'ın herkese açık `/models` uç noktasından yeniden doğrulanan güncel fiyatlandırma ($0.25/M girdi, $1.50/M çıktı — Sprint 3A/3B'dekiyle aynı): girdi ≈ $0.00117, çıktı ≈ $0.003468, **toplam tahmini maliyet ≈ $0.0046** (bir ABD senti bile değil).
12. **Frontend'de gerçek sonuçlar görsel olarak doğrulandı** — ama bu kez gerçek Docker frontend'i yerine (ki gerçek backend'e, port 8080'e bağlı), izole backend'e (8081) işaret eden **geçici, ayrı bir `vite` dev sunucusu** (`--mode e2e-verification --port 5174`, geçici bir `.env.e2e-verification` dosyasıyla, doğrulama sonunda ikisi de silindi) kullanıldı — gerçek Docker frontend container'ı hiç etkilenmedi. Job Detail sayfasında hem CV Optimizer'ın 3 önerisi (kategori/öncelik rozetleri, mevcut/önerilen ifade, kanıt alıntıları) hem Interview Preparation'ın 4 konusu (öncelik, alt konular, odak noktaları, "Projects to mention: Order Fulfillment Service", skill gap) **API yanıtıyla birebir eşleşecek şekilde** render edildi. Career Development sayfasında da (iş ilanı seçildikten sonra) aynı iki bölüm, fictional "Kubernetes" yetkinliği ve "Order Fulfillment Service" projesiyle birlikte doğru render edildi.
13. **Bir gerçek, ama Sprint 3C'yle ilgisiz teknik sorun bulundu**: `GET /api/resumes/{id}` beklenen `404` yerine `500` döndürüyor (bkz. `docs/CHALLENGES.md` #23). CV Optimizer/Interview Preparation akışlarını etkilemiyor (frontend bu uç noktayı hiç çağırmıyor) — **düzeltilmedi**, kapsam bilinçli olarak genişletilmedi, Sprint 3E kontrol listesine eklendi.
14. **Yalnızca bu geçişte oluşturulan geçici kaynaklar temizlendi**: izole veritabanı (`DROP DATABASE careerpilot_e2e_verification`), yerel backend süreci (durduruldu), geçici `vite` sunucusu + `.env.e2e-verification` dosyası (silindi). Gerçek `careerpilot` veritabanına hiçbir yazma işlemi **hiç yapılmadı** — doğrulama öncesi/sonrası `user_profile`/`resume`/`skill`/`project` tablolarının satır içerikleri `md5` hash'iyle karşılaştırılıp **birebir aynı** olduğu teyit edildi (bkz. aşağıdaki "Hassas veri ve baseline kontrolü").
15. **Hassas veri kontrolü**: izole backend'in yerel log dosyasında ve tüm repo'da API anahtarının ham değeri `grep -F` ile arandı — **bulunamadı**. `.env` hâlâ `.gitignore` ile izleniyor, stage'li değil.
16. **Regresyon**: Backend **81/81**, Frontend **22/22** (ikisi de kapanış geçişi sonrası yeniden çalıştırıldı, değişiklik yok), `docker compose ps` hâlâ 3/3 (gerçek servisler hiç yeniden başlatılmadı).
17. Bu bölüm + `docs/CHALLENGES.md` (#23) + `docs/PROJECT_STATUS.md` (Sprint 3E kontrol listesi dahil) güncellendi. Yerel commit (`feat: implement AI cv optimizer and interview preparation`) kullanıcı onayıyla oluşturuldu.

### Hassas veri ve baseline kontrolü (özet)
| Kontrol | Sonuç |
|---|---|
| OpenRouter'a gönderilen payload'da gerçek ad/CV/skill/proje var mı? | ❌ Hayır — izole veritabanı sıfırdan oluşturuldu, yalnızca kurgusal veri içeriyordu (çağrı öncesi tek tek sorgulanıp doğrulandı) |
| Gerçek `careerpilot` veritabanına herhangi bir yazma oldu mu? | ❌ Hayır — izole backend örneği yalnızca `careerpilot_e2e_verification`'a bağlandı |
| Gerçek `user_profile`/`resume`/`skill`/`project` satırları değişti mi? | ❌ Hayır — doğrulama öncesi/sonrası `md5` hash'leri birebir aynı |
| Çalışan Docker servisleri (postgres/backend/frontend) etkilendi mi? | ❌ Hayır — `docker compose ps` boyunca kesintisiz "Up" kaldı, yeniden başlatılmadı |
| API anahtarı herhangi bir log/dosyada sızdı mı? | ❌ Hayır — `grep -F` ile arandı, bulunamadı |
| Toplam ücretli çağrı (retry dahil) | 4/4 — sınıra tam uyuldu, aşılmadı, hiç retry gerekmedi |

## Onay bekleyen adımlar
Yerel commit oluşturuldu (`feat: implement AI cv optimizer and interview preparation`). **Push veya deployment yapılmadı, Sprint 3D başlatılmadı** — bunlar ayrı bir onay gerektirir. Uygulama çalışır durumda bırakıldı (`docker compose ps` — 3/3, gerçek OpenRouter yapılandırmasıyla, test verisi temizlenmiş durumda).
