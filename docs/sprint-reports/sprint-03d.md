# Sprint 3D Raporu — Bulk Job Analysis (FR-06) & AI Career Roadmap (FR-07)

**Tarih:** 2026-12-08
**Süre:** ~1 oturum (Sprint 3C'nin devamı)

## Kabul kriterleri — durum

### FR-06 | Bulk Job Analysis

| Kriter | Durum | Kanıt |
|---|---|---|
| Pozisyon ve kıdem filtreleri | ✅ | `GET /api/bulk-job-analysis/candidates?search=&seniority=` — mevcut `JobPostingRepository.search()` yeniden kullanıldı |
| Teknoloji ve yetkinlik görülme sıklığı | ✅ | `TechnologyFrequency.occurrenceCount` — `TechnicalScoreCalculator.TECHNICAL_CATEGORIES` (SKILL/CERTIFICATION/SOFT_SKILL) ile aynı kapsam |
| Mandatory/Preferred/Unspecified dağılımı | ✅ | `ImportanceDistribution` |
| Matched/Partial/Missing/Unverified dağılımı | ✅ | `MatchDistribution` |
| Kişisel skill gap analizi | ✅ | `topSkillGaps` — `missingCount + partialCount`'a göre sıralanmış en fazla 15 teknoloji |
| Analiz coverage bilgisi | ✅ | `coverageRate = analyzedCount / selectedCount * 100` |
| Analiz edilmemiş ve outdated ilanların gösterilmesi | ✅ | `notAnalyzedJobPostings`/`outdatedJobPostings` + `candidates` uç noktasında seçim öncesi rozetler |
| Mevcut Job Analysis sonuçları yeniden kullanılır | ✅ | `BulkJobAnalysisService`, `JobAnalysisService.getLatest()`'i doğrudan çağırır — kendi analiz mantığını tekrarlamaz |
| Aynı teknoloji bir ilanda yalnızca bir kez sayılır | ✅ | `BulkJobAnalysisServiceTest`/`BulkJobAnalysisModuleTest` — bir ilan içinde aynı normalleştirilmiş isme sahip birden fazla gereksinim varsa en yüksek önem derecesine sahip olan tek temsilci sayılır |
| Teknoloji isimleri deterministik normalize edilir | ✅ | `TechnologyNormalizer` (`trim` + `Locale.ROOT` ile küçük harf + boşluk sıkıştırma) — bkz. aşağıdaki "Karşılaşılan problemler" |
| Belirli bir ilan sayısı zorunluluğu / ödeve özel iş akışı yok | ✅ | `@NotEmpty List<Long> jobPostingIds` dışında hiçbir sayı/iş akışı kısıtı yok — 1'den N'e kadar herhangi bir seçim kabul edilir |
| Toplu analiz otomatik ücretli AI çağrısı oluşturmaz | ✅ | `BulkJobAnalysisService` hiçbir `OpenRouterClient` bağımlılığı içermez; `noAiCallIsMadeByBulkAnalysisItself` testiyle doğrulandı |
| İstatistikler backend'de hesaplanır | ✅ | Tamamı saf Java aggregation — AI'den hiçbir sayısal değer gelmez |

### FR-07 | AI Career Roadmap

| Kriter | Durum | Kanıt |
|---|---|---|
| Hedef pozisyon + mevcut yetkinlik/seviye + portföy + (varsa) toplu analiz üzerinden kişiselleştirilmiş 6 aylık plan | ✅ | `RoadmapService.generate()` — `ProfileSnapshotBuilder` + opsiyonel `BulkJobAnalysisService.analyze()` özeti |
| Roadmap için toplu ilan analizi zorunlu değil | ✅ | `RoadmapGenerateRequest.jobPostingIds` opsiyonel/boş olabilir — `demandSummary` boşsa prompt "No job-posting demand data was provided" der |
| Monthly objective / Priority skills / Technical subtopics / Practical learning tasks / Suggested portfolio projects / Measurable completion criteria / Skill gap ve öneri gerekçeleri | ✅ | `MonthlyPlanResponse` (+ `RoadmapTask` satırları practical tasks için) |
| Plan kaydedilir, görevler tamamlandı işaretlenebilir, ilerleme yüzdesi backend'de hesaplanır | ✅ | `PATCH /api/roadmap/tasks/{taskId}/status`, `RoadmapResponse.progressPercentage` her zaman güncel `RoadmapTask` satırlarından hesaplanır, hiç saklanmaz |
| Kullanıcının onayı olmadan yetkinlik seviyeleri değiştirilmez | ✅ | Kod tabanının hiçbir yerinde `Skill.currentLevel`'a roadmap akışından yazma yoktur; görev tamamlama yalnızca `RoadmapTask.status`'ü değiştirir |
| İşe alınma garantisi verilmez | ✅ | Prompt talimatı + `RoadmapResponse.disclaimer` |
| Eğitim süresi profesyonel deneyim olarak değerlendirilmez | ✅ | Prompt talimatı ("NEVER claim that completing a learning task is equivalent to professional work experience") + disclaimer |
| Mevcut OpenRouter/prompt/JSON validation/cache altyapısı yeniden kullanılır | ✅ | `RoadmapPromptV1`/`RoadmapValidator`/`OpenRouterClient` — `CvOptimizationService`/`JobAnalysisService` ile birebir aynı desen |
| Roadmap/RoadmapTask entity'leri değerlendirildi | ✅ | `RoadmapTask` hiç değişmedi (zaten yeterliydi); `Roadmap` genişletildi (bkz. V6) |
| Cache, outdated, force re-analysis, plan geçmişi desteklenir | ✅ | `RoadmapModuleTest` — cache/force/outdated testleri; force (aynı girdi) aynı satırı günceller, girdi değiştiğinde yeni satır oluşturur (eski `outdated=true` olarak saklanır kalır) |
| Sage & Sand + İngilizce + responsive | ✅ | Yalnızca mevcut token sınıfları |
| Loading/empty/error durumları | ✅ | `RoadmapSection.tsx`, `BulkJobAnalysisSection.tsx` |
| Sahte istatistik veya hardcoded kullanıcı verisi yok | ✅ | Tüm sayılar backend'den; frontend hiçbir sabit/örnek veri göstermez |

## Mimari kararlar

- **Bulk Job Analysis hiçbir yeni tablo/cache gerektirmedi.** AI çağrısı içermediği için önbelleğe almanın (ekstra tablo + cache-key yönetimi) hiçbir maliyet avantajı yok — her istek, güncel `JobAnalysis`/`Requirement` verisiyle anında (request-time) yeniden hesaplanır. Bu, "gereksiz mühendislik karmaşıklığından kaçın" ilkesiyle doğrudan uyumlu.
- **Bulk Job Analysis, `JobAnalysisService.getLatest()`'i doğrudan çağırır.** Kendi "outdated" mantığını tekrar yazmak yerine mevcut servisin ürettiği `outdated` bayrağına güvenir — "mevcut Job Analysis sonuçlarını yeniden kullan" talebinin birebir karşılığı.
- **Roadmap, tek tablo + JSON içerik, ikinci kez.** Sprint 3C'deki `Preparation` deseni (betimsel/doğrulanmış AI çıktısını JSON olarak sakla, ilişkisel/işaretlenebilir kısmı ayrı satır tut) burada da uygulandı: ay bazlı betimsel alanlar `roadmap.content`'te JSON, "practical tasks" ise ayrı `roadmap_task` satırları. `RoadmapTask` zaten Sprint 1'den beri bu ihtiyacı karşılayacak şekilde tasarlanmıştı (hiç şema değişikliği gerekmedi).
- **Yeni bağımlılık yönü: `roadmap` → `analysis`.** FR-07'nin "varsa toplu ilan analizi" ve "mevcut altyapıyı yeniden kullan" talepleri, `RoadmapService`'in `BulkJobAnalysisService` ve `ProfileSnapshotBuilder`'ı (ikisi de `analysis` paketinde) çağırmasını gerektiriyordu. Bu, CLAUDE.md'deki modül bağımlılık yönüne (`analysis`/`roadmap`/`profile` → `ai`) **ek, döngüsel olmayan** bir kenar olarak eklendi ve belgelendi — `analysis` hiçbir zaman `roadmap`'e bağımlı değil.
- **Kanıtsız öneri filtresi burada yok — ve bu kasıtlı.** CV Optimizer'daki "evidence olmadan öneri gösterme" kuralı, roadmap'e taşınmadı: bir roadmap görevi kullanıcının HENÜZ bilmediği bir teknolojiyi öğrenmesini önermek üzere var olur (bu, CV Optimizer'ın "gerçek deneyimi olduğu gibi göster" amacından temelde farklıdır). Bunun yerine üç farklı, roadmap'e özgü kısıtlama uygulandı: (1) işe alınma garantisi yok, (2) öğrenme ≠ profesyonel deneyim, (3) yetkinlik seviyeleri kullanıcı onayı olmadan değişmez.

## Test sonuçları (gerçek çıktı)

### Backend — `./mvnw test` (`set -a && source ../.env && set +a` ile)
```
Tests run: 108, Failures: 0, Errors: 0
```
(Sprint 3C'de 81/81 idi; +27 yeni test — `TechnologyNormalizerTest` 3, `RoadmapValidatorTest` 8, `BulkJobAnalysisModuleTest` 8, `RoadmapModuleTest` 8.)

### Frontend — `vitest run`
```
Test Files  9 passed (9)
     Tests  29 passed (29)
```
(Sprint 3C'de 22/22 idi; +7 yeni test — `BulkJobAnalysisSection.test.tsx` 2, `RoadmapSection.test.tsx` 5.) `npm run build` başarılı (tip kontrolü dahil).

### Flyway
`V6__ai_career_roadmap.sql` hem test veritabanına (otomatik) hem gerçek Docker geliştirme veritabanına (`careerpilot`, port 5433) sıfırdan uygulandı; backend log'u `Successfully applied 1 migration to schema "public", now at version v6` ile doğruladı. Migration öncesi/sonrası gerçek kullanıcı verisi (`user_profile`/`resume`/`skill`/`project`/`job_posting`: 1/1/1/1/0) değişmedi.

## Karşılaşılan problemler

### Türkçe yerel ayar (locale) `toLowerCase()` çağrısını bozuyordu — FR-06'nın "deterministik" şartını bizzat ihlal ediyordu
**Sorun:** `TechnologyNormalizerTest.caseAndWhitespaceVariantsNormalizeToTheSameKey` ilk çalıştırmada başarısız oldu: `"SPRING BOOT".toLowerCase()` beklenen `"spring boot"` yerine `"sprıng boot"` (noktasız "ı") üretti.
**Teşhis:** Bu makinenin/JVM'in varsayılan yerel ayarı Türkçe — Türkçe'de `'I'.toLowerCase()` İngilizce'deki gibi `'i'` değil, noktasız `'ı'`'ya dönüşür ("dotted/dotless i" kuralı). `String.toLowerCase()` (parametresiz hâli) platformun varsayılan yerel ayarını kullanır.
**Önemli not:** Bu, yalnızca bu geliştirme makinesine özgü bir hata değildi — **aynı kod, farklı bir sunucu/konteyner yerel ayarında FARKLI bir normalleştirilmiş anahtar üretirdi** (ör. "SPRING BOOT" Türkçe yerel ayarda `"sprıng boot"`, İngilizce'de `"spring boot"` olurdu), ki bu tam olarak FR-06'nın "teknoloji isimlerini deterministik olarak normalize et" şartının **tersidir**. Test bu hatayı ilk denemede, gerçek bir canlı ortama hiç ulaşmadan yakaladı.
**Çözüm:** `TechnologyNormalizer.normalize()`, `toLowerCase()` yerine kasıtlı olarak `toLowerCase(Locale.ROOT)` kullanacak şekilde düzeltildi — yerel ayardan tamamen bağımsız, her ortamda aynı sonucu üreten bir dönüşüm.
**Ders:** Bir metni "deterministik" şekilde karşılaştırma/gruplama anahtarına çevirirken `toLowerCase()`/`toUpperCase()`'in parametresiz hâli asla kullanılmamalı — her zaman `Locale.ROOT` (veya başka sabit bir yerel ayar) açıkça belirtilmeli. Bu, bu koddaki ilk kullanım olduğu için daha önce hiç karşılaşılmamıştı; gelecekte eklenecek benzer bir normalleştirme/gruplama anahtarında bu kalıp varsayılan olarak uygulanmalı.

Bu dışında yeni bir teknik sorun bulunmadı.

## Değişen/eklenen dosyalar (özet)

```
backend/src/main/resources/db/migration/V6__ai_career_roadmap.sql   (yeni, V1-V5 değişmedi)
backend/.../analysis/      — TechnologyNormalizer, BulkJobAnalysisService, BulkJobAnalysisController (yeni)
                              dto/ (JobPostingAnalysisStatus, TechnologyFrequency, ImportanceDistribution,
                              MatchDistribution, BulkJobAnalysisRequest/Response) — yeni
                              TechnicalScoreCalculator.TECHNICAL_CATEGORIES paket-görünür yapıldı (yeniden kullanım için)
backend/.../roadmap/       — RoadmapService, RoadmapController, RoadmapRepository, RoadmapTaskRepository (yeni)
                              dto/ (MonthContentResponse, PracticalTaskResponse, MonthlyPlanResponse,
                              RoadmapResponse, RoadmapGenerateRequest, TaskStatusUpdateRequest) — yeni
                              Roadmap entity'sine cache/status/outdated/token/content/source sütunları
backend/.../ai/prompt/      — RoadmapPromptV1 (yeni)
backend/.../ai/schema/      — RoadmapExtractionResult, RoadmapValidator (yeni)
backend/src/test/.../analysis/ — TechnologyNormalizerTest, BulkJobAnalysisModuleTest (yeni)
backend/src/test/.../roadmap/  — RoadmapModuleTest (yeni)
backend/src/test/.../ai/schema/ — RoadmapValidatorTest (yeni)
frontend/src/api/          — types.ts (genişletildi), bulkJobAnalysis.ts, roadmap.ts (yeni)
frontend/src/features/job/ — BulkJobAnalysisSection.tsx(+test) (yeni)
frontend/src/features/roadmap/ — RoadmapSection.tsx(+test) (yeni)
frontend/src/pages/JobManagementPage.tsx — <BulkJobAnalysisSection/> eklendi
frontend/src/pages/CareerDevelopmentPage.tsx — <RoadmapSection/> eklendi
CLAUDE.md — modül listesi ve bağımlılık yönü güncellendi (roadmap → analysis)
docs/{API,DATABASE,DEVELOPMENT_LOG,PROJECT_STATUS}.md, bu rapor — güncellendi
```

## Docker doğrulaması (mock olmayan, gerçek Docker stack üzerinde — AI çağrısı hariç)

`docker compose build backend frontend` ile imajlar sorunsuz yeniden oluşturuldu (ilk denemede frontend build'i `RoadmapSection.test.tsx`'teki kullanılmayan bir import yüzünden `tsc -b` hatasıyla başarısız oldu — yerel olarak hemen düzeltilip yeniden build edildi, imaj hiç güncellenmeden kaldı). `docker compose up -d` ile ayağa kaldırıldı. Backend log'u `V6` migration'ının gerçek Docker veritabanına uygulandığını ve uygulamanın hatasız başladığını doğruladı. Migration öncesi/sonrası gerçek kullanıcı verisi (`user_profile`/`resume`/`skill`/`project`: 1/1/1/1) değişmeden korundu.

Yerel test JWT'siyle (gerçek şifreyle ilgisi yok) tarayıcıda: Job Management sayfasında yeni "Bulk Job Analysis" bölümünün boş durumu (filtre girişleri, "No job postings match these filters", "Analyze 0 selected") ve Career Development sayfasında yeni "AI Career Roadmap" bölümünün boş durumu ("No career roadmap yet", "Generate Career Roadmap" butonu, "Include job postings from Bulk Analysis (optional)" genişletilebilir seçici) Sage & Sand stiliyle doğru render edildiği görsel olarak doğrulandı; gerçek "Spring Boot" yetkinlik kaydının değişmeden göründüğü teyit edildi. Ağ istekleri incelendi: `GET /api/roadmap` beklenen `404`'ü döndü. **Hiçbir "Generate"/"Analyze" butonuna tıklanmadı** — gerçek bir OpenRouter çağrısı tetiklenmemesi için.

## Bilinçli olarak yapılmayanlar / eksikler
- Calendar/Insights entegrasyonu — Sprint 3D talebi yalnızca FR-06/FR-07'yi kapsıyordu.
- Recharts (bağımlılık olarak zaten mevcut ama hiç kullanılmamış) Bulk Job Analysis'in dağılım görselleri için kullanılmadı — basit CSS çubuklarıyla (mevcut token'larla) yapıldı; ilk grafik benzeri gösterim için yeni bir kütüphane entegrasyonuna başlamak yerine kapsamı dar tutmak tercih edildi.
- Subagent/paralel ajan kullanılmadı; refactoring yalnızca doğrudan gerekli olan tek bir noktada yapıldı (`TechnicalScoreCalculator.TECHNICAL_CATEGORIES`'in paket-görünür yapılması — Bulk Job Analysis'in aynı kategori kümesini tekrar tanımlamaması için); global Docker prune çalıştırılmadı.

## Sprint 3E için korunan açık noktalar (ilk geçiş itibarıyla)
Önceki kapanış geçişlerinde kaydedilen üç madde (yeniden analiz tutarsızlığı, zorunlu deneyimin PARTIAL değerlendirilmesi, `GET /api/resumes/{id}` → 500/405) bu sprintin ilk (mock-only) geçişinde **dokunulmadan** korundu — bkz. `docs/PROJECT_STATUS.md` "Sprint 3E kontrol listesi". Kapanış geçişinde bir dördüncü madde daha eklendi (bkz. aşağıda).

### Onay bekleyen adımlar (ilk geçiş)
Commit/push/deployment yapılmadı, Sprint 3E başlatılmadı. Gerçek bir OpenRouter API çağrısı ile canlı doğrulama yapılmadı (kullanıcı talebiyle — tüm testler `@MockitoBean OpenRouterClient` ile mock'landı); canlı doğrulama, Sprint 3C'deki izole test veritabanı yöntemiyle ayrı onayla yapılacak. Uygulama çalışır durumda bırakıldı (`docker compose ps` — 3/3, gerçek OpenRouter yapılandırmasıyla, gerçek kullanıcı verisi değişmeden).

## Kapanış geçişi (2026-12-08, kullanıcı talebiyle, gerçek OpenRouter API ile canlı doğrulama)

Kullanıcı Sprint 3D'yi onaylayıp FR-06/FR-07'nin gerçek bir OpenRouter çağrısıyla doğrulanmasını istedi — Sprint 3C'deki izole veritabanı yöntemi yeniden kullanıldı, **en fazla 3 ücretli çağrı** sınırıyla (Sprint 3C'deki 4'ten az — Bulk Job Analysis hiç AI çağırmadığı için bütçenin tamamı Roadmap'e ayrılabildi).

### İzolasyon ve ücretsiz test verisi üretimi (yeni teknik: stub OpenRouter sunucusu)
Sprint 3C'deki aynı teknik (ayrı veritabanı `careerpilot_e2e_verification`, ayrı yerel backend, port 8081) kullanıldı. Bulk Job Analysis'in "birkaç farklı analiz sonucu" ihtiyacını **ücretsiz** karşılamak için yeni bir teknik eklendi: `OPENROUTER_BASE_URL`, OpenRouter'ın `chat/completions` zarfını taklit eden, istek gövdesindeki bir işaretçi dizesine göre önceden yazılmış bir JSON yanıtı döndüren yerel bir Python HTTP sunucusuna (port 8092) yönlendirildi. Bu, gerçek `OpenRouterClientImpl`/`JobAnalysisService` kod yolunu (cache key hesaplama, PII redaksiyonu, hata işleme dahil) birebir çalıştırır, hiçbir ücret oluşturmaz. **Bir mühendislik notu:** Spring'in `RestClient`'ı isteği `Transfer-Encoding: chunked` ile gönderir; stub'ın ilk sürümü yalnızca `Content-Length`'e güvendiği için boş gövde okudu — chunked gövdeyi elle çözen bir okuyucu eklenerek düzeltildi.

### Bu geçişte bulunan üç gerçek, ciddi backend hatası (hepsi düzeltildi)
Test verisi hazırlanırken ("birkaç farklı kurgusal ilan ve analiz sonucu oluştur" adımı) üç ayrı, gerçek hata bulundu — tam detaylar `docs/CHALLENGES.md` #25-27'de:

1. **`BulkJobAnalysisService.candidates()` `readOnly=true` idi** ama içeride yazabilen `jobAnalysisService.getLatest()`'i çağırıyordu (outdated bayrağını tazelerken `save()` yapabilir) — CHALLENGES.md #13'ün bir tekrarı, yeni kodda. `readOnly` kaldırıldı.
2. **Daha ciddi:** `getLatest()`'in attığı `ResourceNotFoundException`, çağıran `BulkJobAnalysisService` tarafından hemen `try/catch` ile yakalansa bile, kendi `@Transactional` sınırından (REQUIRED propagation, paylaşılan fiziksel transaction) geçerken transaction'ı rollback-only işaretliyordu — seçilen ilanlardan HERHANGİ BİRİ analiz edilmemişse (Bulk Job Analysis'in listelemesi gereken en sık senaryo!) tüm uç nokta `500` veriyordu. `JobAnalysisService`'e `Optional<JobAnalysisResponse>` dönen, istisna fırlatmayan bir `findLatestIfExists()` eklendi; `BulkJobAnalysisService`'teki iki döngü buna geçirildi.
3. **`ProfileSnapshotBuilder.build()` deterministik değildi:** `Project.relatedSkills` bir `HashSet<Skill>` ve `Skill` `equals`/`hashCode` override etmiyor — bu yüzden aynı, değişmeyen profille art arda iki çağrı FARKLI `profileVersionHash` üretebiliyordu (yinelemenin HashSet'in iç hash dağılımına bağlı olması nedeniyle). Bu, dört AI özelliğinin (JobAnalysis/CvOptimization/InterviewPreparation/Roadmap) TAMAMININ önbellek anahtarını etkileyen, sahte "outdated" işaretlemesine ve gereksiz ücretli yeniden analize yol açabilecek bir hataydı. `project.getRelatedSkills().stream().map(Skill::getName).sorted()...` ile düzeltildi; yeni regresyon testi: `ProfileSnapshotBuilderTest`.

Üçü de **109 otomatik testin hiçbirinde ortaya çıkmadı** (ilk ikisi, ilgili senaryoyu zaten test eden `BulkJobAnalysisModuleTest` dahil) — `@IntegrationTest`'in kendi sınıf seviyesi `@Transactional`'ı (readOnly olmayan) fiziksel transaction'ı zaten açmış/bir Hibernate oturumunu paylaşır durumda olduğu için, iç metotların `readOnly`/istisna davranışı ve Set'in session-içi tutarlı nesne kimliği testler içinde gizli kalıyor. Yalnızca gerçek bir HTTP isteğinin kendi taze transaction'ını/oturumunu açtığı canlı testte ortaya çıkabilirlerdi — CHALLENGES.md #13'ün dersinin üçüncü kez doğrulanması.

### Bulk Job Analysis doğrulaması (ücretsiz, stub üzerinden)
4 kurgusal ilan oluşturuldu (Nova Systems/Backend Engineer/Senior, Cirrus Cloud/Platform Engineer/Senior, DataWorks/Backend Developer/Mid, Helios Cloud/DevOps Engineer/Senior — bilinçli olarak analiz edilmeden bırakıldı). İlk 3'ü stub üzerinden analiz edildi: Java (iki ilanda, biri "Java" biri "java" — normalizasyonu test etmek için), Kubernetes (iki ilanda, farklı önem/eşleşme durumlarıyla), PostgreSQL, Terraform, Python, Django, ve bir EXPERIENCE gereksinimi (teknoloji sıklığına asla girmemesi gerektiğini test etmek için).

1. **Normalizasyon + ilan başına tek sayım elle doğrulandı**: "Java"/"java" tek bir `occurrenceCount=2` girdisine birleşti; Kubernetes'in iki farklı önem/eşleşme durumu (PREFERRED/MISSING ve MANDATORY/PARTIAL) doğru toplandı (`mandatoryCount=1, preferredCount=1, partialCount=1, missingCount=1`); EXPERIENCE gereksinimi listede **hiç görünmedi**. Tüm sayılar elle hesaplanan beklentilerle **birebir eşleşti**.
2. **Coverage**: 4 ilan seçilip 3'ü analiz edilmiş durumda `coverageRate=75.0`; tek bir ilanla (minimum sayı zorunluluğu yok) `coverageRate=100.0`.
3. **Analiz edilmemiş/outdated yönetimi**: Helios Cloud doğru şekilde `notAnalyzedJobPostings`'te listelendi; profile yeni bir sertifika eklendiğinde (ücretsiz) analiz edilen 3 ilanın tamamı doğru şekilde `outdated=true` oldu (hiçbir AI çağrısı yapılmadan — stub'ın istek sayacı hiç artmadı).
4. **Boş liste reddi**: `{"jobPostingIds":[]}` → `400` (bean validation).
5. **Hiçbir ücretli AI çağrısı tetiklenmediği doğrulandı**: stub'ın istek sayacı, 3 seeding çağrısından sonra hem mock-seeding fazında hem gerçek-OpenRouter fazında Bulk Job Analysis çağrılarıyla **hiç artmadı**.

### AI Career Roadmap doğrulaması (3 gerçek, ücretli çağrı, hiç retry gerekmedi)
1. **Çağrı 1** (toplu analiz OLMADAN): `200 SUCCESS`, 1047 girdi + 1194 çıktı token. 6 ay, tamamı gerçek profil kanıtına dayalı (Kubernetes 2/5 → "deepen operational proficiency", Java 4/5 + "Internal Tooling Platform" projesi → ay 3/6'da doğru referans alındı). Her görev somut ve ölçülebilir (ör. "Reduce p99 latency by 20%", "Successfully bootstrap a 3-node cluster").
2. **Çağrı 2** (toplu analiz İLE, aynı 3 analiz edilmiş ilanla): `200 SUCCESS`, 1171 girdi + 1397 çıktı token. **Bağımsız, belirgin şekilde farklı bir ikinci plan** — Terraform/Python/Django (ilanlarda talep edilen ama profilde eksik/kısmi teknolojiler) doğru şekilde önceliklendirildi, her biri gerçek "skill gap" gerekçesiyle ("Terraform is a critical missing skill... frequently appears in target job postings").
3. **Görev tamamlama + ilerleme elle doğrulandı**: Çağrı 1'in planında 2 görev `DONE` işaretlendi → ilerleme `0% → 16.67% → 33.33%` doğru hesaplandı; `GET /api/skills` ile yetkinlik seviyelerinin (`Java: 4`, `Kubernetes: 2`) **hiç değişmediği** teyit edildi.
4. **Outdated + force re-analysis**: profile yeni bir yetkinlik ("Terraform", seviye 1) eklenince (ücretsiz) en son plan (Çağrı 2'ninki) doğru şekilde `outdated=true` oldu. **Çağrı 3** (force=true, aynı ilan seçimiyle): `200 SUCCESS`, 1180 girdi + 1762 çıktı token. **Yeni bir `roadmap.id=3` satırı oluşturuldu** (girdi gerçekten değiştiği için) — yeni plan, yeni Terraform seviyesini doğru yansıttı ("moving from your 1/5 rating is essential").
5. **Geçmiş korunduğu doğrulandı**: Çağrı 3'ten SONRA, veritabanı doğrudan sorgulanarak Çağrı 1'in planının (`roadmap.id=1`) 2 tamamlanmış görevinin **hiç değişmeden** kaldığı, Çağrı 2'nin planının (`id=2`, artık `outdated=true`) 12 görevinin de bozulmadan durduğu teyit edildi — yalnızca "latest" (`GET /api/roadmap`) değişti, geçmiş veri silinmedi.
6. **Toplam: tam 3/3 ücretli çağrı kullanıldı, hiç retry gerekmedi** (backend `com.careerpilot.ai.usage` log'unda 3/3 `result=SUCCESS`).
7. **Token tüketimi ve tahmini maliyet**: 3 çağrı toplamı **7751 token** (3398 girdi + 4353 çıktı). `google/gemini-3.1-flash-lite` için güncel fiyatlandırma ($0.25/M girdi, $1.50/M çıktı, OpenRouter'ın herkese açık `/models` uç noktasından yeniden doğrulandı): toplam tahmini maliyet **≈ $0.0074**.

### Frontend'de gerçek sonuçlar görsel doğrulandı
Gerçek Docker frontend'i yerine (ki gerçek backend'e, port 8080'e bağlı), izole backend'e (8081) işaret eden geçici bir `vite` dev sunucusu (port 5174) kullanıldı — gerçek Docker frontend container'ı hiç etkilenmedi. Career Development sayfasında Çağrı 3'ün 6 aylık planı (öncelik rozetleri, subtopics, practical tasks checkbox'ları, proje fikirleri, "Done when" kriterleri, skill gap gerekçeleri) **API yanıtıyla birebir eşleşecek şekilde** render edildi; bir görev checkbox'ı canlı tıklanıp ilerlemenin anında `0/12 → 1/12`'ye güncellendiği doğrulandı (sonra geri tıklanıp eski hâline getirildi). Job Management sayfasında 4 ilan + doğru rozetler (Not analyzed/Outdated) görüldü; 4'ü de seçilip "Analyze 4 selected" tıklanarak **gerçek Bulk Job Analysis sonucu** (coverage %75, dağılımlar, teknoloji sıklık tablosu, "Your top skill gaps" rozetleri) elle doğrulanan değerlerle birebir render edildiği teyit edildi.

### Temizlik, hassas veri kontrolü ve regresyon
- İzole veritabanı `DROP DATABASE` ile silindi; stub sunucu, yerel backend süreci ve geçici `vite` sunucusu + `.env.e2e-verification` durduruldu/kaldırıldı.
- Gerçek `careerpilot` veritabanına hiç yazma yapılmadı — `user_profile`/`resume`/`skill`/`project` satır içerikleri `md5` hash'iyle doğrulama öncesi/sonrası **birebir aynı** bulundu; çalışan 3 Docker servisi boyunca kesintisiz "Up" kaldı.
- API anahtarı izole backend/stub log dosyalarında ve tüm repo'da arandı, bulunamadı. `.env` hâlâ izlenmiyor/stage'li değil.
- Backend **109/109** (+1 yeni regresyon testi — `ProfileSnapshotBuilderTest`), Frontend **29/29**, `npm run build` hatasız.

### Sprint 3E kontrol listesine eklenen yeni madde
Bean validation hata mesajlarının Türkçe dönmesi (`@NotEmpty` için "boş değer olamaz") — aynı kök neden (JVM varsayılan yerel ayarı), ama gerçek üründen hiç ulaşılamayan, dar kapsamlı bir bulgu; global bir `spring.mvc.locale` kararı gerektirdiği için bu kapanışta düzeltilmedi, Sprint 3E'ye eklendi. Önceki üç madde (yeniden analiz tutarsızlığı, PARTIAL deneyim değerlendirmesi, `GET /api/resumes/{id}` 500/405) **dokunulmadan** korundu.

## Onay bekleyen adımlar
Yerel commit oluşturuldu (`feat: implement bulk job analysis and AI career roadmap`). **Push veya deployment yapılmadı, Sprint 3E başlatılmadı** — bunlar ayrı bir onay gerektirir. Uygulama çalışır durumda bırakıldı (`docker compose ps` — 3/3, gerçek OpenRouter yapılandırmasıyla, gerçek kullanıcı verisi değişmeden).
