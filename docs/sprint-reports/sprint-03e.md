# Sprint 3E Raporu — Integration Tests & Stabilization

**Tarih:** 2026-12-08
**Süre:** ~1 oturum (Sprint 3D'nin devamı)
**Kapsam:** Hiçbir yeni özellik yok — mevcut AI modüllerinin sağlamlaştırılması ve Sprint 3D kapanışında kayda geçirilen bekleyen teknik sorunların çözümü. Son yerel commit (sprint başında): `e3f5ecb`.

## Görev 1 — Bekleyen teknik sorunlar

| Sorun | Durum | Kanıt |
|---|---|---|
| Job Analysis yeniden analiz tutarsızlığı | **İyileştirildi** (tamamen çözülmedi, bilerek) | `OpenRouterProperties.temperature` eklendi (varsayılan 0.2); `JobAnalysisPromptV1`'e teknoloji/SKILL çıkarım kuralı eklendi (prompt `v2`'ye yükseltildi); `JobAnalysisService.dedupeTechnicalDuplicates()` — tek yanıt içindeki yinelenen teknik gereksinimleri normalleştirip birleştirir |
| Zorunlu minimum deneyim "NOT MET" gösterimi | ✅ | `JobAnalysisSection.tsx`: eligibility kartları `MISSING` → **"Not Met"** gösterir; backend'in `experienceEligibility` zaten Technical Score'dan bağımsızdı (değişmedi) |
| `GET /api/resumes/{id}` → 500 yerine 405 | ✅ | `GlobalExceptionHandler.handleMethodNotSupported()` — `GlobalExceptionHandlerTest` + canlı Docker doğrulaması |
| İngilizce arayüzde Türkçe validation mesajı | ✅ | `CareerPilotBackendApplication`'da static `Locale.setDefault(Locale.US)` — `BulkJobAnalysisModuleTest` + canlı Docker doğrulaması |

**Neden "tamamen çözülmedi" (madde 1)?** Kullanıcı açıkça "LLM çıktısının tamamen deterministik olduğunu iddia etme" talimatı verdi. Üç değişiklik (düşük `temperature`, daha katı prompt kuralı, tek-yanıt-içi dedup) gerçek LLM varyansını **azaltır**, ortadan kaldırmaz — sağlayıcı tarafındaki örnekleme/donanım farkları nedeniyle aynı girdiyle farklı çağrılar hâlâ küçük farklılıklar üretebilir.

**Neden madde 2 "backend değişikliği değil, UI değişikliği"?** `TechnicalScoreCalculator.mandatoryEligibility()` zaten MANDATORY bir EXPERIENCE/EDUCATION/LANGUAGE gereksinimi karşılanmadığında `RequirementMatchStatus.MISSING` döndürüyordu ve bu alan zaten `technicalScore` hesabına hiç katılmıyordu (ayrı, bağımsız bir "eligibility" alanı). Gerçek eksik, bu `MISSING` değerinin frontend'de ham enum metniyle ("MISSING") belirsiz gösterilmesiydi — kullanıcı bunu bir zorunlu-koşul ihlali olarak mı yoksa sıradan bir eksik teknik beceri olarak mı okuyacağını ayırt edemiyordu. JSON alan adı/değeri değişmedi (geriye dönük uyumlu), yalnızca `JobAnalysisSection.tsx`'teki etiketleme fonksiyonu değişti.

## Görev 2 — Transaction ve cache regresyon testleri

**Kök neden analizi:** Sprint 3D'de bulunan üç hatanın (`docs/CHALLENGES.md` #25/#26/#27) 109 otomatik testin hiçbirinde ortaya çıkmamasının nedeni araştırıldı. Sonuç: `@IntegrationTest`'in sınıf seviyesindeki `@Transactional`'ı, test metodu boyunca TEK bir fiziksel transaction/Hibernate oturumu paylaştırır — gerçek üretimde ise her HTTP isteği kendi taze transaction'ını/oturumunu açar. Bu fark tam olarak üç hatanın da ortaya çıkabilmesi için gereken koşuldu.

**Çözüm:** Yeni bir meta-anotasyon, `com.careerpilot.NonTransactionalIntegrationTest`, eklendi — `@IntegrationTest` ile birebir aynı kurulum ama **`@Transactional` YOK**. Bu anotasyonu kullanan `com.careerpilot.TransactionBoundaryRegressionTest` (5 test) yazıldı:

| Senaryo | Hangi hatayı kapsıyor | Sonuç |
|---|---|---|
| Analiz edilmiş + hiç analiz edilmemiş ilanların birlikte toplu analizi | #26 (rollback-only poisoning) | ✅ gerçek transaction'da 200 |
| `candidates()`'in outdated bayrağını yerinde güncellemesi | #25 (readOnly ihlali) | ✅ gerçek transaction'da 200, bayrak kalıcı |
| `ProfileSnapshotBuilder` hash'inin TAMAMEN AYRI iki HTTP isteği/Hibernate oturumu arasında kararlılığı | #27 (Set sırası determinizmi) | ✅ `outdated` iki ayrı istekte de `false` |
| Cache hit + force re-analysis (dış test transaction'ı olmadan) | genel regresyon | ✅ aynı satır yerinde güncellendi |
| Yeni roadmap üretildiğinde önceki planın görev ilerlemesinin korunması | genel regresyon | ✅ eski `RoadmapTask.status` değişmedi |

Rollback olmadığı için her test `@AfterEach`'te kendi verisini temizliyor (`jobPostingRepository.deleteAll()` + `userProfileRepository.deleteAll()` — CASCADE ile tüm bağımlı tabloları temizler). Test sonrası `careerpilot_test` veritabanı sorgulanıp **sıfır artık satır** (`user_profile`/`job_posting`/`roadmap`/`skill`/`project` hepsi 0) bulundu.

## Görev 3 — AI entegrasyon kontrolleri

Mevcut test kapsamı (CV Parsing, Job Analysis, CV Optimizer, Interview Preparation, Career Roadmap) şu senaryolar için incelendi: bozuk JSON, zaman aşımı, rate limit, provider hatası, yetkisiz erişim, kanıtsız/uydurma öneri.

**Bulgular:**
- Bozuk JSON → 502 + FAILED: **5 özellikte de** zaten vardı.
- Rate limit (429) / provider hatası (502) / yapılandırılmamış (503): merkezi `AiExceptionHandler` tarafından TÜM controller'lar için tek bir yerde işleniyor; bu eşleme zaten `CvParsingModuleTest` ile kanıtlıydı — 4 diğer özellikte TEKRARLAMAK gerçek bir kapsam artışı sağlamıyordu (saf kod tekrarı).
- Kanıtsız/uydurma öneri guard'ı: 5 özellikte de farklı seviyelerde zaten vardı (`missingAndUnverifiedRequirementsAreReportedWithoutFabricatedEvidence`, `fabricatedSkillWithoutEvidenceIsDroppedWhileGroundedRecommendationsSurvive`, `topicsMissingIdentityFieldsAreDroppedWhileValidTopicsSurvive`, `CvExtractionValidatorTest.dropsItemsMissingTheirKeyIdentifyingField`, `RoadmapValidatorTest` ay/görev doğrulama testleri).
- **Gerçek eksik #1**: `openRouterClient.complete()`'in KENDİSİNİN fırlattığı istisna (ör. zaman aşımı — malformed-JSON testinin kapsadığı ikinci catch bloğundan FARKLI, birinci catch bloğu) sadece CV Parsing'de test ediliyordu. JobAnalysis/CvOptimization/InterviewPreparation/Roadmap'in HİÇBİRİNDE kendi `persistFailure` yolunun bu durumda da doğru çalıştığı doğrulanmıyordu. **Eklendi**: her birine `aiTimeoutBeforeAnyCompletionIsPersistedAsFailedAndReturns504`.
- **Gerçek eksik #2**: diğer dört özelliğin hepsinde var olan "yetkisiz erişim" (`@WithAnonymousUser` → 401) regresyon testi CV Parsing'de eksikti. **Eklendi**: `CvParsingModuleTest.unauthenticatedRequestsAreRejected`.

Hiçbir gerçek, ücretli OpenRouter çağrısı yapılmadı — tüm testler `@MockitoBean OpenRouterClient` ile çalışır (Sprint 3D kapanışında kurulan stub yaklaşımı yalnızca izole canlı doğrulama için tekrar kullanıldı, bkz. Görev 5).

## Görev 4 — Veri güvenliği ve kullanıcı deneyimi

- **AI payload'ları**: `ProfileSnapshotBuilder.build()` incelendi — ad/e-posta/telefon/adres gibi doğrudan kişisel tanımlayıcı YOK, yalnızca hedef pozisyon + yetkinlik/seviye + iş deneyimi (şirket/unvan/tarih/açıklama) + eğitim + sertifika + dil + proje bilgisi gönderiliyor. Serbest metin (Master/Application CV metni, ilan metni) her 5 AI çağrısında da `PiiRedactor.redact()` (e-posta/telefon regex) ile temizleniyor — doğrulandı: `JobAnalysisService`, `InterviewPreparationService`, `CvOptimizationService`, `CvParsingService`, `ProfileSnapshotBuilder`'ın hepsi çağırıyor.
- **Prompt injection koruması**: `UntrustedContentWrapper` ilan metni/CV metni içeren TÜM prompt'larda (`JobAnalysisPromptV1`, `CvOptimizationPromptV1`, `InterviewPreparationPromptV1`, `CvParsingPromptV1`) kullanılıyor. `RoadmapPromptV1` kasıtlı olarak kullanmıyor — ham dış metin almıyor, yalnızca backend-hesaplanan özetler + kullanıcının kendi profilindeki hedef pozisyon metni gönderiliyor (sarmalanacak "güvenilmeyen" bir kaynak yok).
- **Eski sonuçlara erişim**: 5 AI özelliğinin tamamının frontend bölümü (`JobAnalysisSection`, `CvOptimizerSection`, `InterviewPreparationSection`, `RoadmapSection`, `CvParseDialog`) mount'ta `getLatest()` çağırıyor — bu akış Sprint 3E'de değişmedi, mevcut `.test.tsx` dosyalarıyla hâlâ doğrulanıyor.
- **API anahtarı/hassas veri sızıntısı**: `.env`'deki gerçek `OPENROUTER_API_KEY` repo'nun tamamında (`.env` hariç) ve çalışan Docker backend/frontend loglarında arandı — **sıfır eşleşme**. `.env`/`.env.*` `.gitignore`'da, hiçbir commit'te yer almadığı doğrulandı. `AiUsageLogger` yalnızca metadata (model/token/gecikme) loglar — kod incelemesiyle teyit edildi, prompt/CV içeriği veya API anahtarı loglamıyor.

## Görev 5 — Kapanış

- **Backend testleri**: 122/122 geçti (Sprint 3D'nin 109'u + Sprint 3E'nin 13 yenisi: `TransactionBoundaryRegressionTest` 5, `GlobalExceptionHandlerTest` 1, `BulkJobAnalysisModuleTest` +1, `JobAnalysisModuleTest` +2, `CvOptimizationModuleTest`/`InterviewPreparationModuleTest`/`RoadmapModuleTest` +1'er, `CvParsingModuleTest` +1); kapanış onay turunda (2026-12-09, bkz. aşağıdaki bölüm) eklenen 1 test ile birlikte **126/126**.
- **Frontend testleri**: 30/30 geçti (+1 yeni), `npm run build` hatasız; kapanış onay turunda **32/32**.
- **Docker**: `docker compose build backend frontend` ile her iki imaj yeniden oluşturuldu; `docker inspect`/`docker compose up -d` ile konteynerlerin gerçekten yeni imajı kullandığı (timestamp eşleşmesi) teyit edildi. Sprint 3D'nin üç düzeltmesinin ve Sprint 3E'nin iki endpoint-seviyesi düzeltmesinin (405, İngilizce validation mesajı) **çalışan Docker backend'ine de yansıdığı** canlı bir HTTP isteğiyle doğrulandı (var olmayan bir kaynak ID'si kullanılarak, gerçek veri hiç değiştirilmeden).
- **İzole canlı HTTP entegrasyon testi** (Sprint 3C/3D'deki aynı teknik — ayrı veritabanı `careerpilot_e2e_verification` + ayrı yerel backend, port 8081 + yerel stub OpenRouter sunucusu, port 9201): 405 fix, İngilizce validation mesajı, #26 senaryosu (analiz edilmiş+edilmemiş ilanların birlikte toplu analizi) ve #27 senaryosu (profil snapshot hash'inin ayrı HTTP istekleri arasında kararlılığı) **gerçek ağ HTTP istekleriyle** (MockMvc değil, genuine localhost TCP) doğrulandı — hepsi başarılı.
- **Temizlik**: izole veritabanı `DROP DATABASE` ile silindi, yerel backend + stub sunucu süreçleri durduruldu, tüm geçici dosyalar (`stub_openrouter.py`, JWT, loglar) scratchpad'ten kaldırıldı; `backend/data/resumes` klasöründe doğrulama penceresinde oluşmuş hiçbir dosya olmadığı (`find -newermt`) teyit edildi.
- `docker compose ps` → **3/3 ayakta**.

## Düzeltilen hatalar (özet)

1. `GET /api/resumes/{id}` → 500 yerine 405 (CHALLENGES.md #23).
2. Bean validation mesajları Türkçe dönüyordu → İngilizce'ye sabitlendi.
3. Job Analysis re-analysis tutarsızlığı → `temperature` + prompt kuralı + dedup ile azaltıldı (tam determinizm iddia edilmiyor).
4. Zorunlu deneyim "MISSING" rozetinin belirsizliği → frontend'de "Not Met" olarak netleştirildi.
5. Sprint 3D'nin üç transaction/cache hatasının (CHALLENGES.md #25/#26/#27) **hiçbiri otomatik testlerle yakalanamıyordu** → `NonTransactionalIntegrationTest` ile bu yapısal kör nokta kapatıldı.
6. 4 AI özelliğinde eksik olan "AI tamamlanmadan önce zaman aşımı → FAILED" testi eklendi.
7. CV Parsing'de eksik olan "yetkisiz erişim" testi eklendi.

## Kalan açık noktalar (bilerek kapsam dışı — teslim kriteri değil)

- Job Analysis'in yeniden-analiz tutarsızlığı **azaltıldı, ortadan kaldırılmadı** — bu, bir LLM'in doğası; kullanıcı da bunu tam determinizm beklemeden ele almayı istedi.
- AI'nin PARTIAL/MISSING deneyim kararının sayısal olarak çapraz doğrulanması (ör. "6 yıl istenirken profildeki X yıl") backend'de yapılmıyor — profilde yapılandırılmış bir "toplam deneyim yılı" alanı yok, bu ayrı bir veri modeli kararı gerektirir.
- Calendar/Insights entegrasyonu, AI Cover Letter, Recharts tabanlı grafikler — bu sprintin kapsamında değildi (Sprint 3D'den devreden, teslim kriteri değil).
- Job Analysis/Career Roadmap için yalnızca "en son sonuç" uç noktası var, çok-sürümlü bir "history" listesi yok (bkz. aşağıdaki kapanış kontrolü 1).

## Kapanış onay kontrolleri (2026-12-09)

Kullanıcı Sprint 3E'yi onayladıktan sonra, commit öncesi şu 4 kontrol yapıldı (yeni özellik/refactor yok, gerçek OpenRouter çağrısı yapılmadı):

1. **Eski Job Analysis / Career Roadmap sonuçlarının UI'dan erişilebilirliği** — kod incelemesiyle doğrulandı: `JobAnalysisSection.tsx` ve `RoadmapSection.tsx` mount olduklarında backend'deki **en son kayıtlı sonucu** otomatik çekip gösteriyor (`getLatest`, AI'yi tekrar tetiklemiyor), 404'te "empty" state'e düşüyor — backend uç noktaları (`GET /api/jobs/{jobId}/analysis`, `GET /api/roadmap`) da zaten yalnızca "en son" sonucu döndürecek şekilde tasarlı. **Gerçek veritabanında şu an `job_analysis=0`/`roadmap=0`/`job_posting=0` satır olduğu için bu görsel olarak uçtan uca gösterilemedi**; ayrıca birden fazla geçmiş sonucu listeleyen bir "history" ekranı/uç noktası hiç yok (bilinçli tasarım). Kapsam genişletilip test verisi üretilmedi — kalan açık nokta olarak yukarıda belgelendi.
2. **`Locale.US`'ın tarih/saat/sayı formatlama yan etkisi** — kod incelemesiyle doğrulandı, yan etki yok: backend'de yerel-ayar-duyarlı formatlama (`DateTimeFormatter`/`SimpleDateFormat`/`NumberFormat`/`DecimalFormat`) kullanılmıyor; `JacksonConfig`'in `JavaTimeModule`'ü tüm tarih/zamanları ISO-8601 string'e (yerel ayardan bağımsız) serileştiriyor; tüm puanlar `BigDecimal` (o da yerel ayardan bağımsız). `Locale.setDefault(Locale.US)`'ın tek etkisi amaçlanan etki (İngilizce Bean Validation mesajları).
3. **"Not Met" gösterimi + tercih edilen koşulun engel olmaması** — test ile doğrulandı: `TechnicalScoreCalculatorTest`'e eklenen yeni `preferredExperienceRequirementNeverActsAMandatoryEligibilityBlocker` testi, MANDATORY bir EXPERIENCE koşulu MET iken aynı kategoride MISSING bir PREFERRED koşulun `experienceEligibility`'yi hiç etkilemediğini (sonuç `MET` kalıyor) doğruluyor; mevcut `eligibilityIsNullWhenACategoryHasNoMandatoryRequirementsAtAll` testiyle birlikte garanti artık iki senaryoda da test kapsamında. Frontend `MISSING` → **"Not Met"** gösteriyor (`JobAnalysisSection.test.tsx`).
4. **Sayısal deneyim doğrulamasının sınırlaması** — yukarıdaki "Kalan açık noktalar" listesinde zaten belgeli; bu turda yeniden teyit edildi, ek bir karar alınmadı.

Final kontroller: backend 126/126, frontend 32/32; `git status`/`git diff` incelendi; `.env` gitignore'da; gerçek `OPENROUTER_API_KEY` değeri diff'te bulunmadı (grep ile tarandı); working tree'de beklenmeyen dosya yok.

## Onay bekleyen adımlar

Kullanıcı Sprint 3E'yi ve yukarıdaki kapanış kontrollerini onayladı; bunun üzerine tek bir yerel commit oluşturuldu: `fix: stabilize AI modules and strengthen integration testing`. **Push, deployment ve Sprint 4 işlemlerine hâlâ başlanmadı** — bunlar için ayrı kullanıcı onayı gerekiyor. Uygulama çalışır durumda bırakıldı (`docker compose ps` → 3/3, Sprint 3E koduyla yeniden build edilmiş imajlarla), gerçek kullanıcı verisi hiç değiştirilmedi.
