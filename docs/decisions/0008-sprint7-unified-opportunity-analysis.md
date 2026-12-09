# ADR-0008 — Sprint 7: Unified Opportunity Analysis (AI Job Analyzer)

Durum: uygulandı (2026-12-09). Commit/push/deployment yapılmadı.

## Bağlam
Kullanıcı Dashboard'dan yalnızca bir ilan bağlantısı/metni yapıştırarak; uyumluluk, kişiselleştirilmiş CV stratejisi, portföy projeleri, ağ (network) eşleşmesi ve sonraki adımları tek ekranda görmek istiyor. Kaydetme analizden sonra gelir.

## Kararlar
1. **Tek AI çağrısı** (`opportunity-analysis` prompt v1): ilan çıkarımı + gereksinimler + değerlendirme + CV stratejisi + proje önerisi + eylemler. Çağrı transaction dışındadır (`TransactionTemplate` ile hazırlık/kalıcılaştırma). Sonuç aynı `JobAnalysis` kayıtlarına yazılır; mevcut "outdated" mantığı korunur.
2. **Taslak (draft) ilan:** `job_posting.draft = true`, `import_origin = OPPORTUNITY`. Taslaklar ilan listesinde, takvimde ve deadline'larda görünmez; kariyer istihbaratına (benzersiz, güncel analizler) dahildir. "Save" `draft=false` yapar; "Track" yalnızca `SAVED` durumlu başvuru oluşturur (idempotent) — asla `APPLIED` değil.
3. **Cache:** ilan metni `content_hash` + profil özeti hash'i; kullanıcıya özel. `force` ile yeniden analiz.
4. **Güvenli URL çekme** (`job.fetch`): yalnızca http/https; userinfo yok; port 80/443/8080/8443; localhost/.local/.internal ve çözümlenen tüm adresler (loopback, link-local, site-local, CGNAT, multicast, ULA vb.) reddedilir. **DNS rebinding önlemi:** bağlantı, doğrulanan IP'lere özel `PinnedHttpTransport` ile yapılır (yeniden DNS çözümlemesi yok; HTTPS'te SNI + sertifika ana makine adı doğrulaması). En çok 3 yönlendirme, her hedef yeniden doğrulanıp sabitlenir; 5 sn bağlanma / 10 sn toplam zaman aşımı; 2 MB; yalnızca metin içerik türleri; JSON-LD JobPosting öncelikli. **robots.txt** (RFC 9309) uygulanır (yasak → okunmaz; 5xx → güvenli tarafta okunmaz). **LinkedIn'e hiç istek atılmaz** (kullanım koşulları/oturum; kısıt atlatılmaz). Hata → 422 + "metni yapıştır"; AI çağrılmaz.
5. **İçerik güvenilmezdir:** ilan metni prompt'ta güvenilmez veri olarak sarılır; doğrulayıcılar kullanıcı verisine dayanmayan çıktıyı düşürür (olmayan proje, CV'de geçmeyen başlık/alıntı, CV/ilanda olmayan sayı/metrik). Master CV asla otomatik değişmez.
6. **Network eşleşmesi deterministik** (`CompanyNameMatcher`: EXACT/POSSIBLE/NONE). AI'ya kişi verisi gönderilmez; belirsiz eşleşme kesin gösterilmez; referans garantisi verilmez. **Modül bağımlılığı:** `analysis → network` (salt okunur) eklendi; döngü yok.
7. **Kariyer önerileri deterministik, AI'sız** (`CareerRecommendationService`): benzersiz (`identityKey`) ve güncel analizler; ≥3 analiz yoksa öncelik gösterilmez; seviyesi ≥4 olan beceriler öncelik değil; seviye bilinmiyorsa `null` (sıfır değil). Tek tıkla Learning Goal / beceriye özel Roadmap; toplu otomatik kayıt yok.
8. **Token/zaman aşımı varsayılanları:** `OPENROUTER_MAX_INPUT_TOKENS` 4000→12000, `OPENROUTER_TIMEOUT_SECONDS` 60→90 (tek birleşik çağrı daha uzun girdi/çıktı gerektirir).

## Sonuçlar
V11 yalnızca ekleme yapar (`draft`, `content_hash`, `opportunity_analysis`, `OPPORTUNITY` kısıtı). Gerçek OpenRouter doğrulaması kullanıcı onayıyla kapanış geçişinde yapıldı (3 çağrı); bulunan şişirme sorunu için deterministik `inflatesClaims` koruması eklendi (sprint-07.md).
