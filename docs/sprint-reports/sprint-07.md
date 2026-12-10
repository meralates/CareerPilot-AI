# Sprint 7 — Unified AI Career Assistant (2026-12-09)

Karar kaydı: [ADR-0008](../decisions/0008-sprint7-unified-opportunity-analysis.md). Commit/push/deployment yapılmadı. İlk teslimde AI yalnızca mock/stub ile test edilmişti; **kapanış geçişinde (kullanıcı onayıyla) 3 gerçek OpenRouter çağrısıyla canlı doğrulandı** — bkz. "Kapanış geçişi".

## Tamamlananlar
1. **AI Job Analyzer (Dashboard, en üstte):** URL veya metin → "Analyze Opportunity". Elle şirket/pozisyon girişi ve önceden kaydetme gerekmez.
2. **Güvenli URL çekme:** SSRF koruması (özel/yerel adresler, DNS ve yönlendirme kontrolü), zaman aşımları, 2 MB sınırı, içerik güvenilmez (prompt-injection korumalı), erişim kısıtları atlatılmaz; hatada net mesaj + "metni yapıştır"; okunamayan içerik için analiz üretilmez (HTTP 422, AI çağrılmaz).
3. **Tek ekranda birleşik analiz (tek AI çağrısı):** A) deterministik skor + zorunlu gereksinimler + MET/PARTIAL/MISSING/UNVERIFIED + eligibility (işe alım olasılığı değildir); B) kişiselleştirilmiş CV stratejisi (CV neyi vurguluyor / rol neyi vurguluyor, vurgulanacak deneyim, beceri sırası, kanıta dayalı ifade örnekleri; Master CV otomatik değişmez, metrik uydurulmaz); C) gerçek proje kayıtlarından öneri; D) deterministik network eşleşmesi (AI'ya kişi verisi gitmez, belirsiz eşleşme kesin gösterilmez); E) öncelikli eylemler.
4. **Önce analiz, sonra kaydet:** Save Opportunity, Track Application (yalnızca `SAVED`), Optimize CV / Prepare for Interview (ilan detayına bağlantı), Add Skill to Learning Goal. Taslak ilanlar listede/takvimde görünmez; mükerrer kayıt ve AI maliyeti önlenir (cache: içerik hash'i + profil hash'i).
5. **Sürekli kariyer istihbaratı (AI'sız):** benzersiz, güncel analizlerden sıklık; ilan sayısı/kapsam/kanıt görünür; seviyesi bilinmeyen beceri sıfır sayılmaz; <3 güncel analizde öncelik gösterilmez; tek tıkla Learning Goal veya beceriye özel Roadmap, toplu otomatik kayıt yok.
6. **Dashboard sırası:** Analyzer → Recommendations → Recent Job Analyses → Next Actions → Interviews/Deadlines → kompakt istatistikler. Sage & Sand, İngilizce, responsive.
7. **V11** (yalnızca ekleme), `OPENROUTER_MAX_INPUT_TOKENS` 12000, `OPENROUTER_TIMEOUT_SECONDS` 90.

## Gerçek test sonuçları
- **Backend:** tam koşu **245/245 geçti** (0 hata, 0 atlanan). Yeni: `OpportunityAnalysisModuleTest` (19), `UrlSafetyTest` (21), `HtmlTextTest` (3), `CompanyNameMatcherTest` (2).
- **Frontend:** vitest **82/82 geçti**; `tsc -b` ve `npm run build` temiz. Yeni: `JobAnalyzer.test.tsx` (8), Dashboard testleri güncellendi + yerleşim sırası testi.
- **Gerçek HTTP (izole `careerpilot_e2e_s7` DB, yerel backend, yerel sahte OpenRouter, kurgusal kullanıcılar):**
  - **S1** Java ağırlıklı CV × .NET ilanı: skor 66.67; "Java ve Spring Boot odaklı → .NET odaklı", tailored=true; ".NET Inventory API" önerildi.
  - **S2** Network: "Sam Rivera / Engineering Manager / EXACT"; başka kullanıcının kişisi görünmedi; AI istemine e-posta/telefon gitmedi.
  - **S3** Tekrarlayan boşluk: "RabbitMQ appears in 3 of your 4 analyzed job postings (required in 3). Your current level is 2/5…"; yeni kullanıcıda öneri boş.
  - **S4** URL hatası: localhost:8081, 169.254.169.254, ftp:// reddedildi; example.com okunamadı → 422; her durumda AI çağrılmadı. Gerçek bir herkese açık sayfa (Wikipedia) başarıyla çekildi (çekme+HTML hattı doğrulandı).
  - **S5** İzolasyon: başka kullanıcı 404, boş dashboard, Master CV yoksa "No Master CV found".
  - Cache: aynı istek ikinci kez AI çağırmadı; taslak `/api/jobs` ve `/api/applications`'ta görünmedi.
- **Tarayıcı (yerleşik Browser, e2e ortamı):** giriş, Dashboard sırası, yapıştırılmış metinle analiz (tüm bölümler), Save ("No application was created"), Add RabbitMQ to Learning Goals, tekrar analizde "Reused earlier analysis — no new AI call", SSRF'li URL'de net hata + paste-text yönlendirmesi, mobil (375 px) düzen — hepsi doğru.
- **S6 Regresyon:** ErrorBoundary (`AppLayout`/`main.tsx`, `ErrorBoundary.test.tsx` geçti); PWA `vite.config.ts`: yalnızca statik dosyalar precache, `runtimeCaching` yok, `/api/` fallback dışında → API yanıtları cache'lenmez; Resume CV AI hata yönetimi Sprint 5 testleriyle kapsanır (tüm suite geçti). Not: bu turda Resume CV AI hatasını tarayıcıda ayrıca yeniden denemedim.
- **Docker:** yalnızca bu projenin backend/frontend imajları yeniden derlendi (global prune yok); öncesinde `backups/pre-sprint7-20261209-220018.sql`. V11 gerçek DB'ye uygulandı; satır sayıları öncesi/sonrası aynı (app_user 1, skill 25, job_posting 0, resume 1, roadmap_task 46). Health UP, frontend 200 (5173), yeni uç nokta tokensız 401.
- **AI maliyeti:** 0 gerçek çağrı. Geçici e2e süreçleri durduruldu, e2e DB silindi.

## Karşılaşılan problemler
Bkz. CHALLENGES #40–#44 (Jackson 3 eksik primitive, `%` biçimlendirme, HTML metin artefaktları, `APP_LEGACY_EMAIL`, başarısız URL'de eski sonucun görünür kalması).

## Kalan eksikler / bilinenler
- ~~URL çekme robots.txt'e bakmaz; DNS-rebinding TOCTOU~~ → kapanış geçişinde giderildi.
- ~~Canlı OpenRouter ölçülmedi~~ → kapanış geçişinde ölçüldü. İlan olmayan bir sayfada gerçek modelin 502 (gereksinim yok) davranışı canlı denenmedi (birim testle kapsanıyor).
- Dashboard'dan yeniden analiz URL/metnin yeniden girilmesini gerektirir.
- "Optimize CV" ve "Prepare for Interview" ilan detay sayfasına gider (yeni akış yok).
- ~~Başarısız URL analizinde önceki sonuç panelde kalır~~ → giderildi (analiz başlarken önceki sonuç temizlenir).
- Kayıtta gerçek DB'de ilan yok (job_posting 0), bu yüzden gerçek veriyle uçtan uca gösterim yapılmadı.

---

# Kapanış geçişi (kullanıcı onayı sonrası, 2026-12-09)

Yeni özellik eklenmedi; yalnızca güvenlik/doğrulama kapanışı. Commit: yerel (push/deployment yok).

## 1. URL güvenliği ve işlevselliği
- **DNS rebinding giderildi:** `PinnedHttpTransport` (JDK `HttpClient` yerine) yalnızca `UrlSafety` tarafından DOĞRULANAN IP'lere bağlanır; doğrulamadan sonra DNS yeniden çözümlenmez. HTTPS'te SNI + ana makine adı sertifika doğrulaması (`HTTPS` endpoint identification) açıktır. Her yönlendirme hedefi yeniden doğrulanır ve yeniden sabitlenir (en çok 3 adım, toplam 10 sn, 2 MB, chunked desteği, sıkıştırma istenmez).
- **robots.txt (RFC 9309 alt kümesi):** `RobotsRules` (User-agent grupları, Allow/Disallow, `*`/`$`, en uzun eşleşme). Yasaksa sayfa hiç okunmaz; robots.txt 4xx → serbest; 5xx/ulaşılamaz → güvenli tarafta durulur (okunmaz). Her yeni ana makine (yönlendirme dahil) için yeniden kontrol edilir.
- **LinkedIn:** ayrıca değerlendirildi — yalnızca oturumla/kullanım koşullarıyla erişilebilir ve otomatik okumaya izin vermez; `linkedin.com` ve alt alan adlarına **hiç istek atılmaz**, "metni yapıştır" mesajı verilir. Erişim kısıtı atlatılmaz.
- **Güvenli çekme sağlandığı için özellik devre dışı bırakılmadı;** metin yapıştırma her zaman korunur.
- **Gerçek ilan doğrulaması:** gerçek `fetcher` ile herkese açık bir Arbeitnow ilan sayfası (robots.txt izin veriyor) TLS üzerinden okundu → 12 201 karakter temiz metin (başlık/şirket/konum/açıklama doğru). `https://www.linkedin.com/jobs/view/…` → reddedildi (istek atılmadı); `http://localhost:8080/x` → reddedildi.
- **Başarısız analizde eski sonuç:** `JobAnalyzer` her yeni analizin başında önceki sonucu temizler; başarısızlıkta yalnızca hata + paste-text gösterilir (yeni vitest testi).
- **Yeni testler:** `RobotsRulesTest` (5), `SafeJobPageFetcherTest` (9: pinned adres, rebinding'de tek DNS sorgusu, özel adrese/metadata'ya yönlendirme reddi, robots yasağı, robots 5xx kapalı-hata, LinkedIn, giriş duvarı/403), `PinnedHttpTransportTest` (4: gerçek soket — Host başlığı, chunked, boyut sınırı, yönlendirme izlememe).

## 2. Gerçek AI kalite testi (izole DB `careerpilot_e2e_s7`, kurgusal veri)
Yöntem: izole veritabanı + yerel backend + **çağrı sayacı/üst sınırlı yerel proxy** (en çok 3 istek OpenRouter'a iletilir; anahtar kaydedilmez), `OPENROUTER_MAX_RETRIES=0`. Kurgusal kullanıcı "Dana Example": Java ağırlıklı Master CV (7 yıl Java/Spring; kurum içi bir .NET API), 10 yetkinlik (Java 5, C# 3, ASP.NET Core 3, EF Core 3, SQL Server 3, RabbitMQ 1…), 3 proje (Payment Gateway Service [Java], Fleet Telemetry Pipeline [Java/Kafka], Order Tracking API [.NET]), "Northwind Digital GmbH"de bir network kişisi. Kurgusal, .NET ağırlıklı ilan Dashboard'dan yapıştırıldı. Model: ortam değişkeninden (`google/gemini-3.1-flash-lite`).

| Çağrı | İş | Süre | Girdi/Çıktı token | Maliyet |
|---|---|---|---|---|
| 1 | Dashboard analizi (tarayıcıdan) | 9.6 sn | 2 164 / 1 822 | $0.00327 |
| 2 | Aynı ilan, `force` (prompt sıkılaştırması sonrası) | 9.2 sn | 2 265 / 1 801 | $0.00327 |
| 3 | Resume CV AI ayrıştırma (kurgusal CV) | 2.5 sn | 1 036 / 623 | $0.00119 |
| **Toplam** | **3 çağrı, 0 retry** | | **9 711 token** | **≈ $0.0077** |

**Analiz başına API çağrısı: 1.** (Aynı içerik tekrar gönderilince 0 — cache.)

Doğrulananlar (gerçek model çıktısından):
- **Gereksinim çıkarma:** 7 zorunlu gereksinim doğru çıkarıldı (5+ yıl backend, C#, ASP.NET Core, EF Core, SQL Server, RabbitMQ, otomatik test); ilan metnindeki "nice to have" (Azure, Docker, CI/CD, mentorluk) zorunluya karıştırılmadı.
- **Deterministik puan:** teknik uyumluluk **58.33%**, kapsam 100%; iki çağrıda aynı (puan modelden bağımsız, backend'de hesaplanıyor). Deneyim şartı (5+ yıl) ayrı "eligibility" olarak **Met**, puana karışmadı.
- **Zorunlu şartlar ayrı:** C#/ASP.NET Core/EF Core/SQL Server/RabbitMQ → PARTIAL (kanıt: "C# level 3/5" …), otomatik test → MET (kanıt: "Testcontainers; JUnit 5 ve Mockito").
- **Java→.NET CV stratejisi:** "Java/Spring Boot-centred → .NET-centred", `needsTailoredCv=true`. Öneri: "Reorder the CV to prioritize the .NET Order Tracking API project and C# experience…". Vurgulanacak deneyim: *Order Tracking API, Brightwave Logistics* — kanıt (CV'den birebir): "Built the internal Order Tracking API in C# with ASP.NET Core 8, Entity Framework Core and SQL Server". Beceri sırası: C#, ASP.NET Core ↑, Java ↓. Cümle önerisi: "building Java and Spring Boot services" → "building backend services using C#/.NET and Java/Spring".
- **Proje önerisi:** yalnızca "Order Tracking API" (gerekçe: "Directly matches the required tech stack (C#, ASP.NET Core, EF Core, SQL Server)"; teknolojiler projenin kendi kaydından); Java projeleri doğru şekilde önerilmedi.
- **Network:** "Mira Keller · Engineering Manager · Northwind Digital GmbH — EXACT"; "bir bağlantı referans garantisi vermez" uyarısı; HIGH öncelikli eylem.
- **Uydurma yok (kanıt dayalı):** olmayan şirket/proje/deneyim/metrik üretilmedi; RabbitMQ eksikliği açıkça belirtildi ("lacks significant experience with RabbitMQ", Kafka'dan köprü kurma önerisi).
- **Resume CV AI (Sprint 5 düzeltmesi):** kurgusal CV başarıyla ayrıştırıldı (`SUCCESS`, 2.5 sn, `finish_reason` hatası yok): 1 eğitim, 2 iş deneyimi, 11 yetkinlik; kurgusal olmayan kayıt eklenmedi. Not: ikinci işin "2018–2021" aralığı tarihe çevrilmedi (başlangıç/bitiş `null`) — veri uydurmaktansa boş bırakıldı; kullanıcı onay ekranında düzeltir.

### Gerçek modelde bulunan kalite sorunları ve düzeltmeleri
1. **Şişirilmiş özet önerisi (ciddi):** her iki çağrıda da önerilen mesleki özet CV'de olmayan iddialar içeriyordu ("high-scale … systems", "Proven track record", "Proficient in C#/.NET"). Mevcut doğrulayıcılar yalnızca sayı/metrik yakalıyordu. **Düzeltme:** prompt'a açık kural + **deterministik koruma** (`inflatesClaims`: şişirici niteleyici profilde geçmiyorsa öneri düşer, genel uyarı gösterilir; hem özet hem cümle örnekleri). Gerçek iki çıktı korumadan geçirilerek tekrar oynatıldı: ikisi de düşürülüyor (`high-scale`+`proven track record` / `high-scale`+`proficient`). **Not:** düzeltme sonrası yeni bir canlı çağrı yapılmadı (bütçe bitti); koruma gerçek çıktılar + birim testle doğrulandı.
2. **Cinsiyet varsayımı:** 1. çağrıda "her/she" kullanıldı. **Düzeltme:** prompt kuralı; 2. çağrıda "The candidate…" (canlı doğrulandı).
3. **Gözlem (değiştirilmedi):** yalnızca beceri envanterinde düşük seviyeyle (RabbitMQ 1/5) bulunan beceri PARTIAL sayılıyor; CV'de kanıt yok. Puan bu yüzden biraz iyimser olabilir; "Add RabbitMQ/C#/ASP.NET Core to Learning Goals" eylemleri seviye 3 beceriler için de çıkıyor (PARTIAL kuralı). Davranış bilinçli bırakıldı.

## 3. Final doğrulama
- **Testler:** backend **265/265** (önceki 245 + 20 yeni; 0 hata/atlanan), frontend **83/83**, `tsc -b` + `npm run build` temiz. Backend testleri `.env`'den JWT sırrı alınıp `OPENROUTER_*` boşaltılarak koşuldu (gerçek AI çağrısı yok).
- **Geçici kaynaklar:** proxy, izole backend, vite (5174), `careerpilot_e2e_s7` DB silindi; gerçek veriye dokunulmadı.
- **Hassas veri taraması:** izlenen + izlenmeyen 598 dosyada `.env` sırları (API anahtarı, JWT sırrı, parola hash'i), anahtar kalıpları ve kişisel e-posta/ad **bulunmadı**; `.env` ve `backups/` git'te yok/ignore. Test verisi tamamen kurgusal (`example.test`).
- **Docker:** yalnızca bu projenin backend/frontend imajları yeniden derlendi, servisler ayakta: backend health UP, frontend 200 (5173), yeni uç nokta tokensız 401; gerçek veri değişmedi (app_user 1, skill 25, job_posting 0, resume 1, roadmap_task 46); e2e DB kalmadı.
- **Commit:** yerel `feat: unify AI career intelligence and personalized job analysis` (push/deployment yok).


---

## Final Quality & UX Fix (2026-12-10)

Kullanıcının gerçek testlerinde (Mecostech, OREDATA) görülen doğruluk ve kullanım sorunları düzeltildi. Yeni modül/özellik yok; **gerçek OpenRouter çağrısı yapılmadı** (canlı kabul testini kullanıcı yapacak). Yerel commit/push/deployment yapılmadı.

### Değişiklikler
1. **Tek giriş alanı (Smart Input):** Dashboard'da tek, otomatik büyüyen textarea ("Paste a job posting link or the full job description..."). Bağlantı/metin otomatik ayrılır (`lib/smartInput.ts`, backend `SmartInput`), takip parametreleri ve #fragment güvenle temizlenir, uzun bağlantılar doğrulamada takılmaz (`url`/`input` sınırı genişletildi; saklanan URL ≤ 500). LinkedIn: ağ isteği yapılmadan "LinkedIn restricts automated access to job postings. Please paste the job description below to continue." — kullanıcı aynı alana metin yapıştırıp devam eder. Genel "invalid fields" yerine alan bazlı mesaj. SSRF/DNS-rebinding/robots korumaları değişmedi (mevcut testler geçiyor).
2. **Doğruluk:** `alternative_group` (V12) ile "A OR B" tek birim — puanlama (`TechnicalScoreCalculator`), kariyer önerileri (`CareerRecommendationService`), toplu analiz (`BulkJobAnalysisService`), CV Optimizer/Interview Prep boşluk listeleri alternatif karşılanmışsa o üyeyi eksiklik saymaz; "AND" gereksinimleri ayrı kalır. `TechnologyCatalog` + `RequirementEvidenceGuard`: React Native≠React, RabbitMQ≠Kafka, Docker≠Kubernetes, Spring Boot≠Spring Security, LLM entegrasyonu≠AI destekli geliştirme — ilişkili teknoloji en fazla PARTIAL; kanıt türü (`evidence_basis`) doğrudan / öz değerlendirme (≥3 MET, 1-2 PARTIAL, 0 kanıt değil) / ilişkili ayrı; kanıtsız MET → MISSING. Zorunlu "N yıl" deneyim koşulu, kayıtlı (staj hariç, çakışmalar birleştirilmiş) profesyonel deneyimle karşılaştırılır. İlanda geçip AI'nin çıkarmadığı katalog teknolojileri (ör. REST API) eklenir, "X or Y" kardeşleri gruba katılır; aynı teknoloji iki adla iki kez puanlanmaz.
3. **Kanıta dayalı CV stratejisi:** `CvClaimGuard` — şişirici niteleyiciler, profilde olmayan kıdem/unvan, mimari iddialar (mikroservis vb.) ve profilde doğrudan kanıtı olmayan teknolojiler (React Native→React) engellenir; özet için kanıt alıntısı zorunlu; vurgu gerekçesi desteksizse atılır; değerlendirme metnindeki sahip olunmayan unvan atılır. İlan gereksinimi/profil dışı teknoloji içeren aksiyonlar ve ilanın karşılanmamış gereksinimi olmayan öğrenme önerileri atılır. Her düzeltme "warnings" olarak şeffaf gösterilir.
4. **Kompakt sonuç:** deterministik karar özeti (`DecisionSummaryBuilder`): Strong Match / Consider Applying / Review Requirements / Low Priority (başvuru önceliği, işe alım tahmini değil); zorunlu durum, güçlü yönler, endişeler, ilk 3 aksiyon, CV stratejisi/portföy/network özeti. Detaylar açılır-kapanır: Detailed Compatibility Analysis (her gereksinim bir kez, alternatifler birlikte), Personalized CV Strategy, Portfolio, Network, Learning Recommendations, Analysis Details (model/token/süre/prompt sürümü). Save/Track/Optimize CV/Prepare for Interview/Learning Goal korundu.
5. **Sürüm/cache:** analiz prompt'u `v2`. Eski analizler silinmez/sessizce değişmez; `meta.rulesOutdated` ile "earlier analysis rules" uyarısı ve "Re-analyze with current profile" düğmesi gösterilir; otomatik toplu yeniden analiz yok (aynı metin cache'ten döner, AI çağrısı yok).

### Test sonuçları (gerçekten çalıştırıldı)
- Backend: **295/295** (önceki 265; +30: `OpportunityQualityFixTest` 16, `RequirementEvidenceGuardTest` 7, `SmartInputTest` 4, `CvClaimGuardTest` 3). Mock AI, kurgusal veri; `OPENROUTER_*` boşaltıldı.
- Frontend: **87/87** (25 dosya), `tsc -b` ve `npm run build` temiz. (ESLint yapılandırması projede yok; çalıştırılmadı.)
- Kabul senaryoları → test eşlemesi: 1 uzun LinkedIn URL (`longLinkedInUrl…`, vitest LinkedIn), 2 tek alana metin (`pastingTheDescription…`), 3 React Native (`reactNativeIsNever…`), 4 Docker OR Kubernetes (`dockerOrKubernetes…`), 5 Java AND Spring Boot (`javaAndSpringBoot…`), 6 RabbitMQ≠Kafka, 7 7 yıllık koşul→Low Priority (`aSevenYear…`), 8 Java CV/.NET ilanı (mevcut `OpportunityAnalysisModuleTest`), 9 kanıtsız CV ifadeleri (`unsupportedCvClaims…`, `CvClaimGuardTest`), 10 açılır-kapanır detaylar (vitest), 11 öneri–gereksinim tutarlılığı (`anAlternativeCovered…`), 12 kullanıcı izolasyonu ve URL güvenliği (mevcut testler değişmeden geçti).
- Tarayıcı doğrulaması (yalıtılmış DB + yerel sahte AI sunucusu, gerçek OpenRouter YOK): uzun LinkedIn bağlantısı → sabit mesaj, istek yok; aynı alana metin → analiz; React → Partial ("related experience only"), Docker/Kubernetes/OpenShift tek güçlü yön, Kubernetes öğrenme önerisi ve "Learn Kafka" aksiyonu ve desteksiz özet düşürüldü; detay bölümleri açılıp kapanıyor.
- Docker: yalnızca proje imajları (backend, frontend) yeniden derlendi ve ayağa kaldırıldı; V12 gerçek veritabanına uygulandı (additive), mevcut kullanıcı verisi korundu. Geçici e2e veritabanı/süreçleri temizlendi.

### Kalan eksikler / bilinenler
- Kanıt koruması yalnızca `TechnologyCatalog`'taki ~35 teknolojiyi kapsar; katalog dışı teknolojilerde AI kararı geçerlidir. Katalog genişletmesi tek dosyadadır.
- "İlanda geçip çıkarılmayan teknoloji" eklemesi şirket tanıtımındaki yığın bahislerini de gereksinim olarak ekleyebilir (UNSPECIFIED önem, warning ile görünür).
- Eski (v1) analizlerin gereksinim satırlarında grup/kanıt türü yoktur; karar özeti yine hesaplanır ama kanıt koruması uygulanmamıştır — "Re-analyze" önerilir (ücretli çağrı kullanıcıdadır).
- Gerçek modelle yeni prompt (v2) canlı doğrulanmadı; kullanıcı kabul testi bekleniyor.


---

## Final Release Fix (2026-12-10)

Yalnızca kullanıcının bildirdiği sorunlar düzeltildi; yeni modül yok. **Gerçek OpenRouter çağrısı yapılmadı.** Commit/push/deployment yapılmadı.

### Kök nedenler
- **Cache:** Dashboard cache kontrolü yalnızca profil hash'ine bakıyordu; prompt ve analiz kuralı sürümünü görmüyordu.
- **Tekrarlanan OREDATA:** farklı analiz sürümü değil, metni az farklı (3071 / 3118 karakter) **iki ayrı ilan kaydı**.
- **Avantaj satırı:** teknoloji kataloğu tüm ilan metnini tarıyordu. Not: OREDATA ilanının *Qualifications* bölümünde de "Kafka or ActiveMQ" geçiyor; Kafka bu yüzden alternatifli bir gereksinim olarak kalır. Yalnızca avantaj satırına dayanan GCP vb. sayılmaz.

### Düzeltmeler
- Cache anahtarı: kural sürümü (`AnalysisRules.VERSION`), prompt `v3`, model, ilan metni, profil/CV/skill/proje, profil özeti ve proje açıklaması. Eski sonuç tek tıkta yenilenir.
- Geçmiş korunur: yeni sürüm yeni satırdır (V13 "ilan başına tek satır" kısıtını kaldırır, `rules_version` ekler).
- `JobPostingContext`: şirket tanıtımı, yan haklar, eğitim/sertifika ve yasal metin gereksinim sayılmaz (iki analiz yolunda da).
- Recent Job Analyses ve kariyer önerileri aynı fırsatı (şirket+pozisyon+lokasyon) bir kez sayar; önceki sonuçlar Job Management analiz geçmişindedir.
- Dashboard: kompakt textarea (en çok 200 px), sonuç sonrası katlanan giriş, Edit Job Description / Analyze Another Job, sonuca otomatik kaydırma, tekrarsız özet. Geçmişten açılan analizde Re-analyze artık o ilanın metnini kullanır (önceden son yazılan metni gönderebiliyordu).

### Doğrulama (gerçekten çalıştırıldı)
- Backend **302/302**, frontend **89/89**, production build temiz.
- Gerçek localhost: sunulan JS paketi yerel build ile aynı; V13 uygulandı; veri sayıları ve `job_analysis` özeti göçten önce/sonra aynı; API yanıtları `no-store`.
- Boş profilli headless Chrome (özel pencere eşdeğeri): service worker aktif, 14 statik girdi, cache'te API yok, derin bağlantılarda beyaz ekran/konsol hatası yok.
- Yalıtılmış DB + sahte AI + proje backend imajı: tek tıkta eski kural sonucu yenilendi, GCP gereksinim olmadı, hata durumunda eski sonuç görünmedi, tüm menü sayfaları açıldı, yeni paket ikinci yenilemede yüklendi.
- Geçici konteyner ve veritabanı silindi. Hassas veri taraması (618 dosya): `.env` değerleri bulunmadı; eşleşmeler yalnızca önceden var olan test parola hash'leri ve eski raporlardaki iki satır.

### Kalanlar
- Gerçek modelle prompt `v3` doğrulanmadı; gerçek hesapla giriş yapılmış ekran da denenmedi (kullanıcı kabul testi).
- Bağlam filtresi bilinen başlık/ifade kalıplarına dayanır; alışılmadık başlıklı ilanlarda avantaj metni kaçabilir.
- Fırsat tekilleştirmesi şirket+pozisyon+lokasyona bağlıdır; AI birinde lokasyon çıkarıp diğerinde çıkarmazsa iki satır görünür.
- Açık kalmış eski sekme yeni sürümü ancak yenilemeyle alır (Safari'de bir-iki yenileme). Safari'de ayrıca test edilmedi.
- Uygulama içi tarayıcı service worker kaydını engelliyor; PWA kontrolü bu yüzden Chrome'da yapıldı.


---

## Final User Acceptance Fixes (2026-12-10)

Yalnızca kullanıcı kabul incelemesinde belirlenen düzenlemeler. **Gerçek OpenRouter çağrısı yapılmadı.** Commit/push/deployment yapılmadı.

### Düzeltmeler
- **Job Management:** üç sekme (Saved Jobs, Analysis History, Applications). Smart/Bulk Import ve Discover arayüzden kaldırıldı; backend uç noktaları ve veriler duruyor. Yeni analiz Dashboard'a yönlendirir; manuel form ikincil "Add manually". Geçmiş: şirket/pozisyon/tarih/puan filtresi, sürüm etiketi, "Needs re-analysis"; Bulk Job Analysis bu sekmede.
- **My Skills:** kompakt tablo, ad araması + kategori filtresi, küçük seviye göstergesi.
- **Deneyim aralıkları:** `ExperienceRange` (0–3 → min 0 max 3; 3+ / at least → min; up to → max). Staj yalnızca ilan açıkça kabul ediyorsa deneyime sayılır. Alan deneyimi ayrı değerlendirilir. Kural sürümü r4, prompt v4; eski analizler yalnızca bu yüzden "outdated" sayılmaz.
- **CV / öğrenme / portföy korumaları:** yeni sorumluluk veya iş deneyimi uyduran ifadeler elenir; MET yetkinlik öğrenme önerisi olmaz; proje teknolojileri yalnızca portföy kaydından gelir.
- **Insights, Dashboard önerileri, Career Reports:** ortak `AnalysisScope` (kaydedilsin/kaydedilmesin tüm başarılı, güncel, benzersiz analizler) ve `SkillDemandAggregator`. Rapor geçmiş staj unvanını mevcut pozisyon olarak göstermez; önerilerde "job demand / profile" ayrımı.
- **Settings:** parola değiştirme (BCrypt, mevcut parola doğrulaması, diğer oturumlar düşer), AI dil/detay tercihi (V14), Privacy & Data, About, Sign out.

### Bilinen sınırlar
- Türkçe çıktı gerçek modelle denenmedi (yalnızca prompt yönergesi ve cache anahtarı testli).
- Backend'in deterministik uyarı/karar metinleri ve arayüz İngilizce kalır.
- Fırsat tekilleştirmesi şirket+pozisyon+lokasyona bağlıdır.
- PII maskeleme kalıp tabanlıdır; iş deneyimi açıklaması ve skill notları maskelenmez (Privacy metninde belirtildi).

### Test değişiklikleri
- `CareerIntelligenceTest.createJob` iki ilana farklı lokasyon verir (aynı şirket+pozisyon+lokasyon artık tek fırsat sayılır).
- Kaldırılan import panellerinin 3 arayüz testi silindi; 3 yeni test eklendi.
- Backend **322/322**, frontend **89/89**, production build temiz.

### Son kapanış (2026-12-10)
- Settings yerleşimi: iki sütun (mobilde tek), parola formu modalda, gizlilik metinleri açılır bölümlerde, kompakt AI tercihleri. İşlev değişmedi; kullanıcı onayladı.
- `SkillsTab`: beklenmeyen/boş API yanıtı artık hata durumuna düşer, sayfa çökmez (regresyon testleri eklendi).
- README ve `.env.example` güncellendi: sıfır kurulumda `APP_LEGACY_EMAIL` zorunlu (V9, V2 örnek kayıtları yüzünden), kayıt ekranından hesap açma; örnek AI zaman aşımı/girdi sınırı compose varsayılanlarıyla eşitlendi.
- Backend **322/322** (JDK 21), frontend **96/96**, production build temiz.
