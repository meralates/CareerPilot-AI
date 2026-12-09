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
