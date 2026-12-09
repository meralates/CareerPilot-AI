# Sprint 5 — Product Experience & Core Improvements

**Tarih:** 2026-12-09 · **Durum:** Geliştirme tamamlandı (auth hariç), onay bekliyor. Commit/push yapılmadı.
**Son commit:** `c59f5fc` (değişmedi).

## Tamamlananlar
| # | Konu | Sonuç |
|---|---|---|
| 1.1 | Beyaz ekran | İki kök mekanizma bulundu ve kapatıldı (nginx SPA fallback'in eksik JS'e HTML dönmesi; ErrorBoundary yokluğu) + 401 senkronu, güvenli tarih biçimleyiciler, PWA güncelleme ayarları. **Kullanıcı makinesindeki tam sebep birebir yeniden üretilemedi** (bkz. CHALLENGES #32). |
| 1.2 | Resume AI hatası | Gerçek hata: FAILED kaydı rollback ile kayboluyordu; çıktı bütçesi/zaman aşımı artırıldı; `finish_reason=length` açık hata. Gerçek OpenRouter çağrısı **yapılmadı**. Asıl tetikleyici kesinleştirilemedi (CHALLENGES #34). |
| 1.3 | Docker sürümü | Çalışan imajla (izole DB'de) gerçek HTTP: `smallSample` mevcut, V8 uygulandı. Eski imaj bulgusu: build cache (CHALLENGES #33). |
| 3 | Dashboard | Selamlama (ad), 5 metrik (Active Applications, Upcoming Interviews, Network Follow-ups, Active Learning Goals, Roadmap Progress), gerçek sıfır = 0, loading/error/empty ayrık, empty-state aksiyonları; "sprint" metinli Settings placeholder'ı gerçek sayfayla değişti. |
| 4 | My Profile | CV benzeri Overview, fotoğraf (yükle/değiştir/kaldır/önizleme, JPEG/PNG ≤ 2 MB, imza doğrulama, yetkili erişim), deterministik/elle özet, iletişim + linkler, Edit Profile, `Export CV (.docx)` (bölüm/proje/fotoğraf seçimi; Apache POI 5.4.1; AI yok). |
| 5.1–5.3 | Skills | Career Development: **My Skills** / **Learning Goals** ayrımı, `Create Learning Goal`, Import Skills (önizleme, doğrulama, örnek dosya, duplicate raporu; üzerine yazma yok), V8 migration. |

## Ertelenen / onay gerektiren
- **§2 Authentication & Registration: UYGULANMADI.** `docs/decisions/0006-multi-user-auth-impact-and-migration-plan.md` hazır, onayınız bekleniyor.
- 25 yetkinliklik JSON'un gerçek hesaba aktarımı sizin tarafınızdan (uygulamadan) yapılacak.

## 25 yetkinlik dosyası
`docs/samples/skills-inventory-25.json` (yalnızca `name`, `category`, `currentLevel`; öğrenme hedefi/hedef seviye/tarih/IN_PROGRESS yok). Mevcut 4 kayıttan 4'ü (Java, Spring Boot, C#, ASP.NET Core) çakışacak: önizlemede mevcut ve dosyadaki değer gösterilir, **mevcut kayıtlar korunur**. Kategoriler mevcut kayıtlarla uyumlu (`Language`, `Framework`) + `Database, Architecture, DevOps, Messaging, Engineering Practice, AI`.

## Testler (gerçek sonuçlar)
- Backend: **156/156** (önceki 149 + 7 yeni: skill/goal ayrımı, import duplicate, profil/foto, docx export, auth, FAILED kaydı kalıcılığı). Not: testler için `.env` değişkenleri ortama alınır, `OPENROUTER_*` **boşaltılır** (gerçek AI çağrısı yok). İzole `careerpilot_test` DB.
- Frontend: **63/63** (önceki 57 + ErrorBoundary, sayfalar arası geçiş, foto doğrulama, Skills/Goals ayrımı, dashboard güncellemeleri). `tsc -b` ve `vite build` temiz.
- Gerçek tarayıcı (izole backend + dev frontend): giriş, 3 tur × 8 sayfa geçişi (boş/çöken sayfa yok), Dashboard / Career Development / Profile (masaüstü + mobil) görsel kontrol.
- Çalıştırılmayan: Word dosyasının Microsoft Word/LibreOffice'te elle açılması (POI ile yeniden açma + zip/XML içerik doğrulaması yapıldı); gerçek JPEG fotoğrafla tarayıcıdan yükleme (API testi PNG ile); çok kullanıcılı testler (uygulanmadı).

## Veri güvenliği
`pg_dump` yedeği `backups/` (gitignore'lı). V8 öncesi/sonrası **tablo başına içerik hash'i** (eski sütunlar) karşılaştırıldı: **birebir aynı**; 4 skill'in 1 öğrenme hedefi (Spring Boot IN_PROGRESS) korundu. Gerçek DB'ye hiçbir test/AI çağrısı yapılmadı; doğrulama için oluşturulan `careerpilot_verify` DB'si ve test konteyneri silindi.

## Teknik kararlar
Skill/goal: tek tablo + `is_learning_goal` bayrağı (ayrı tablo yerine — mevcut FK'ler, proje ilişkileri ve testler korunur). Dashboard "aktif hedef" = bayrak + `IN_PROGRESS`. Özet: deterministik şablon (AI'sız, kanıtsız iddia yok). CV export: beceri seviyeleri (öz değerlendirme) CV'ye yazılmaz. `OPENROUTER_TIMEOUT_SECONDS` varsayılanı 30→60.

## Çok kullanıcılı auth (ADR-0006) — uygulama
- **Yapılan:** V9 migration (+klon provası), `app_user`, kayıt/giriş/`me`, hız sınırı, `CurrentUser` ile tüm modüllerde sahiplik, `userId` cache anahtarlarında, varsayılan kategoriler olayla, frontend Sign in/Sign up (göster/gizle, doğrulama mesajları), Logout.
- **Testler (gerçek):** backend 168/168, frontend 66/66, `tsc` + production build temiz. İzolasyon testleri: iş ilanı, başvuru, kişi/etkileşim/referral, kategori, profil, yetenek, takvim, insights/dashboard — başkasının kaydı 404.
- **Veri güvenliği:** yedek `backups/careerpilot-pre-v9-*.sql`; `content-check.sh` öncesi/sonrası **birebir aynı**; sahipsiz kayıt 0; legacy hesap id 1 (parola özeti devredildi).
- **Doğrulanamayan:** gerçek parola ile giriş (parola bilinmiyor); tarayıcıda gerçek-hesap uçtan uca denemesi yapılmadı. İzole konteyner smoke testi yetki reddi nedeniyle yapılmadı; yerine MockMvc + gerçek JWT testleri var.
- **Bilinen etki:** AI cache anahtarlarına `userId` eklendiği için mevcut analizler "outdated" görünebilir; yeniden analiz gerekir (ADR kararı).

## Ek izolasyon doğrulaması (2026-12-09)

Kullanıcı gerçek hesabıyla girişi ve Word CV export'unu elle doğruladı. `ArtifactIsolationTest` (4 test, iki gerçek kullanıcı + gerçek JWT, AI istemcisi taklit) eklendi:
- CV dosyası: başkasının `GET /api/resumes/{id}/file`, `PUT extracted-text`, `DELETE` → 404; liste boş.
- Profil fotoğrafı: Bob, Alice'in fotoğrafını göremez (404, `hasPhoto=false`); Bob'un Word CV'sinde görsel yok; Bob'un silmesi Alice'inkini etkilemez.
- AI analizleri: başkasının ilanı için analysis / cv-optimization / interview-preparation GET+POST → 404, AI çağrısı yapılmaz.
- Roadmap: Bob Alice'in roadmap'ini göremez, Alice'in görev durumunu değiştiremez (404); aynı girdiyle Bob önbellekten Alice'in sonucunu almaz (AI iki kez çağrılır).

Sonuç: backend 172/172 geçti.
Bilinen küçük kusur (yeni değil): `cv-optimization` GET/POST `resumeId` parametresi eksikse 400 yerine 500 dönüyor.

## Commit öncesi kapanış (2026-12-09)

- `cv-optimization` (ve genel olarak tüm uç noktalar) eksik zorunlu parametre / hatalı tür için artık 400 döner (`GlobalExceptionHandler`: `MissingServletRequestParameterException`, `MethodArgumentTypeMismatchException`); regresyon testi `ArtifactIsolationTest.missingOrMalformedResumeIdReturns400NotServerError`.
- `App.navigation.test.tsx` yük altında 5 sn zaman aşımına düşebiliyordu (tek başına 3.6 sn); zaman aşımı 20 sn yapıldı.
- Testler: backend 173/173, frontend 66/66, `tsc` ve production build temiz. Docker imajları yeniden derlendi; backend/frontend ayakta (V9 güncel, korumalı uç nokta tokensız 401, `/register` 200).
- Gerçek OpenRouter çağrısı yapılmadı.
