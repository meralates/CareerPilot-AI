# Sprint 6 — Smart Job Management & Career Intelligence (2026-12-09)

Karar kaydı: [ADR-0007](../decisions/0007-sprint6-smart-jobs-roadmap-intelligence.md). Commit/push/deployment yapılmadı.

## Tamamlananlar
1. **Roadmap tam kullanıcı kontrolü:** "Create Manually" (AI yok) ve "Generate with AI"; başlık, hedef rol, süre (1/2/3/6/özel ≤24 ay), haftalık saat, başlangıç tarihi, seçilen beceriler + hedef seviye, kişisel hedefler, isteğe bağlı analiz bağlamı. Seçilmeyen beceriler yalnızca bağlam. Konu/görev ekle-düzenle-sil-taşı (ay/hafta), öncelik, tarih, tamamlama; ilerleme backend'de hesaplanır. Yeniden üretim onay ister ve kullanıcı emeğini/ilerlemeyi silmez. Roadmap geçmişi: Active/Completed/Archived, eski planlar açılır.
2. **Smart Job Import:** yapıştır → AI çıkarımı (1 çağrı) → düzenlenebilir önizleme (eksik alanlar, uyarılar, yinelenen uyarısı) → Save Job / Save & Analyze. Uydurma yok (metinde olmayan şirket/konum/teknoloji düşer).
3. **Bulk Import:** JSON/CSV, örnek dosya indirme, önizleme, doğrulama, yinelenen tespiti, başarı/hata raporu; otomatik analiz yok.
4. **Job Discovery:** Arbeitnow herkese açık API'si (anahtarsız, yapılandırılabilir), anahtar kelime/konum/çalışma modeli, "Save to My Jobs". **LinkedIn desteklenmiyor** (gerekçe ADR-0007 §6); kısıt atlatılmadı, sahte veri yok.
5. **Job Management UX:** Saved Jobs / Smart Import / Bulk Import / Discover / Analysis sekmeleri, her birinde kısa açıklama; "kayıtlı ilan başvuru değildir". Job Analysis geçmişi artık arayüzden erişilebilir (Analysis sekmesi).
6. **Insights üç bölüm:** Application Performance (mevcut, değişmedi) · Market & Skill Gap (kapsam, veri kaynağı, frekanslar, MATCHED/PARTIAL/MISSING/UNVERIFIED, öncelikler, hedef rol uyumu, pozisyon/kıdem karşılaştırması, "Add to Learning Goal/Roadmap") · Rejection & Career Analysis (şirketin belirttiği nedenler ile olası uyumsuzluklar ayrı; yanıtsızlık ret değil; grafikler).
7. **Kariyer raporları:** yalnızca butonla AI; tarihli geçmiş; kanıt dayanaklı; veri yetersizliği açıkça yazılır. Başvuru ekranında (REJECTED) isteğe bağlı ret nedeni + şirket geri bildirimi.
8. **Mimari/güvenlik:** V10 yalnızca ekleme; mevcut OpenRouter/cache/prompt/doğrulama yeniden kullanıldı; her yeni uç nokta sahiplik filtreli (başkasının kaydı 404), cache anahtarlarında userId.

## Gerçek test sonuçları
- **Backend:** tam koşu 200 test; ilk koşuda 1 hata (`DashboardAndInsightsModuleTest` entity'yi `title` olmadan kaydediyordu — V10'un NOT NULL `title` alanı; testte düzeltildi, test 6/6 geçti). Düzeltme sonrası tam koşu yeniden çalıştırıldı: **200/200 geçti** (0 hata, 0 atlanan). Yeni testler: `RoadmapControlTest` (7), `RoadmapIsolationTest`, `JobImportAndDiscoveryTest`, `CareerIntelligenceTest`, `CareerIntelligenceIsolationTest`, `ArbeitnowProviderTest`. Gerçek OpenRouter çağrısı yok (AI istemcisi taklit).
- **Frontend:** vitest 24 dosya / **74 test geçti** (önceki 66), `tsc -b` + `npm run build` temiz.
- **Docker:** yalnızca bu projenin backend/frontend imajları yeniden derlendi; V10 gerçek DB'ye uygulandı (öncesinde `backups/pre-sprint6-*.sql`); satır sayıları aynı (app_user 1, skill 25, roadmap 3, roadmap_task 28, resume 1).
- **Gerçek HTTP (curl, test hesabı):** toplu içe aktarma önizleme/commit (2 oluşturuldu, 1 yinelenen atlandı, analiz başlamadı), elle roadmap + görev ekleme/tamamlama (ilerleme %100), canlı Discovery araması (16 sonuç) ve kaydetme (`DISCOVERY`), başka kullanıcı için roadmap 404, tokensız 401, veri yokken rapor 400, boş skill-gap/ret analizi doğru.
- **Tarayıcı (yerleşik Browser):** giriş, Career Development roadmap geçmişi, Job Management sekmeleri + Discover açıklaması, Insights sekmeleri, Reports sayfası düzgün göründü.

## Karşılaşılan problemler
- Discovery canlıda 502 verdi: Boot 4'te `RestClient` Jackson 3 kullanır, sağlayıcı Jackson 2 `JsonNode` bekliyordu; sahte sağlayıcılı testler bunu yakalamadı. Gövde metin okunup ayrıştırıldı + gerçek HTTP'li `ArbeitnowProviderTest` eklendi.
- İlk toplu içe aktarma denemem `description` olmadan geçersiz sayıldı (beklenen davranış); örnek dosya ile doğrulandı.
- Yerleşik tarayıcıda service worker kaydı hata veriyor (`sw.js` alınamadı); uygulama işlevini etkilemiyor, PWA incelemesi Sprint 7 kapsamında.

## Kalan eksikler / bilinenler
- Yeniden üretim, korunan görevlerin yanında benzer yeni görevler ekleyebilir (tekilleştirme yok).
- 3 eski roadmap geriye dönük `ACTIVE`; kullanıcı arşivleyebilir.
- Discovery tek kaynak (Arbeitnow, ağırlıklı Avrupa), filtreler istemci tarafı; LinkedIn yok.
- Gerçek AI ile Smart Import/Roadmap/Report kalitesi doğrulanmadı (mock AI zorunluydu) — Sprint 7.
- Sprint 7'ye bırakılanlar: prompt/bağlam optimizasyonu, AI kalite/performans, canlı Resume CV AI hata testi, beyaz ekran regresyonu, genel güvenlik/PWA testleri, nihai README/teslim.
