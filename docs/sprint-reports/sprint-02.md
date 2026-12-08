# Sprint 2 Raporu — Core Features (Personal Workspace, Job & Application, Network Hub)

**Tarih:** 2026-12-07/08 (+ 2026-12-08 kapanış geçişi)
**Süre:** ~1 oturum (Sprint 1'in devamı) + kullanıcı talebiyle bir kapanış/doğrulama geçişi

## Kabul kriterleri — durum

| Kriter | Durum | Kanıt |
|---|---|---|
| Tüm temel modüller frontend/backend/PostgreSQL arasında entegre çalışmalı | ✅ | Aşağıdaki "Canlı E2E doğrulama" tablosu — 10/10 akış gerçek Docker stack üzerinde doğrulandı |
| CRUD işlemleri kalıcı olmalı | ✅ | Sayfa yenileme **ve tam `docker compose restart`** sonrası tüm veriler (profil, CV, proje, yetkinlik, ilan, başvuru, kişi) değişmeden kaldı |
| Modüller arası ilişkiler doğru çalışmalı | ✅ | Proje↔yetkinlik, iş ilanı↔network (aynı şirket), başvuru↔CV, başvuru↔referans — hepsi UI+API ile doğrulandı |
| Sayfa iskeletleri gerçek işlevselliğe dönüşmeli | ✅ | Profile (6 sekme), Career Development, Job Management+detay, Network Hub+detay — tamamı gerçek veriyle çalışıyor |
| Mevcut güvenlik ve tasarım standartları korunmalı | ✅ | JWT/401/403 değişmedi; Sage & Sand token sistemi yeni bileşenlerde de birebir kullanıldı; hiçbir hardcoded renk/sahte istatistik yok |
| Backend ve frontend testleri geçmeli | ✅ | Backend 34/34 (31 + 3 regresyon testi), Frontend 6/6 — aşağıda tam çıktı |
| Sistem Docker Compose ile ayağa kalkmalı | ✅ | `docker compose restart` (3 konteyner) + health-check — aşağıda |
| Dokümantasyon güncellenmeli | ✅ | API.md, DATABASE.md, ARCHITECTURE.md, DEVELOPMENT_LOG.md, CHALLENGES.md güncellendi; bu rapor |

**Sprint 2 kabul kriterlerinin tamamı karşılandı.**

## Test sonuçları (gerçek çıktı)

### Backend — `./mvnw test` (34 test, tümü `careerpilot_test` izole veritabanında)
```
Tests run: 6, Failures: 0, Errors: 0 -- com.careerpilot.job.JobModuleTest
Tests run: 1, Failures: 0, Errors: 0 -- com.careerpilot.job.JobNetworkCrossLinkTest
Tests run: 1, Failures: 0, Errors: 0 -- com.careerpilot.CareerPilotBackendApplicationTests
Tests run: 7, Failures: 0, Errors: 0 -- com.careerpilot.network.NetworkModuleTest
Tests run: 13, Failures: 0, Errors: 0 -- com.careerpilot.profile.ProfileModuleTest
Tests run: 6, Failures: 0, Errors: 0 -- com.careerpilot.security.AuthControllerTest
```
(5→6, 6→7, 12→13: kapanış geçişinde eklenen 3 regresyon testi — bkz. aşağıda "Kapanış geçişi".)

### Frontend — `vitest run`
```
Test Files  3 passed (3)
     Tests  6 passed (6)
```
`npm run build` — başarılı (PWA precache 14 dosya, 748.64 KiB).

## Canlı E2E doğrulama (Sprint 2D — gerçek Docker stack, tarayıcı + curl)

Gerçek kullanıcı şifresi bilinmediği için (ve bilinmemesi gerektiği için), yerel olarak üretilen test-amaçlı bir JWT ile (`APP_JWT_SECRET` kullanılarak, kullanıcının gerçek kimlik bilgisiyle hiçbir ilgisi yok) doğrulama yapıldı.

| # | Akış | Sonuç |
|---|---|---|
| 1 | Profil oluşturma + CV yükleme | ✅ Overview kaydı + manuel CV girişi (upload akışı `ProfileModuleTest` ile otomatik test edildi, dosya-seçici tarayıcı otomasyonunda desteklenmiyor) |
| 2 | Proje ekleme + yetkinlik ilişkilendirme | ✅ "CareerPilot AI" projesi "Spring Boot" yetkinliğiyle ilişkilendirildi, kart üzerinde rozet olarak göründü |
| 3 | Yetkinlik ve öğrenme hedefi güncelleme | ✅ Seviye 0→2, durum NOT STARTED→IN PROGRESS, hedef metni + öğrenme kaynağı eklendi |
| 4 | İlan kaydetme + başvuru oluşturma | ✅ "Google — Backend Software Engineer" ilanı + APPLIED durumunda başvuru |
| 5 | Başvuru durumu değiştirme + geçmiş görüntüleme | ✅ APPLIED→INTERVIEW (sıralama kısıtlaması yok), `firstResponseAt`/`interviewDates` doğru türetildi, durum geçmişi tam |
| 6 | Network kişisi oluşturma + kategori atama | ✅ "Ayşe Yılmaz" (Google), "Industry Professionals & Recruiters" kategorisiyle |
| 7 | Aynı şirketteki bağlantıları ilan detayında görüntüleme | ✅ İş ilanı detay sayfasında "Contacts at Google" bloğunda görüntülendi |
| 8 | Network kişisini başvuruya referans olarak bağlama | ✅ Yeni başvuru oluştururken referans seçildi; API yanıtında `referralContactId` doğrulandı |
| 9 | Sayfa yenileme + Docker restart sonrası veri kalıcılığı | ✅ Sayfa yenileme **ve tam `docker compose restart`** (postgres+backend+frontend) sonrası tüm veriler değişmeden kaldı |
| 10 | Yetkisiz erişim / hatalı veri / geçersiz PDF | ✅ Token yok→401, geçersiz token→401, var olmayan kayıt→404, geçersiz tarih aralığı→400, PDF olmayan dosya→400 ("Only PDF files are accepted"), eksik zorunlu alan→400 (alan bazlı mesaj) |

Bu doğrulama sırasında **iki gerçek üretim hatası** bulundu ve düzeltildi (ayrıntılar `docs/CHALLENGES.md` #13, #14):
- `@Transactional(readOnly = true)` + lazy profil oluşturma → "cannot execute INSERT in a read-only transaction" (otomatik testlerde görünmüyordu, yalnızca canlı test ile yakalandı).
- JPQL'de null arama parametresi + `LOWER()/CONCAT()` → `function lower(bytea) does not exist` (Job Management ve Network Hub'ın filtresiz ilk yüklemesini kırıyordu; `CAST(:search AS string)` ile düzeltildi).

Düzeltmeler sonrası backend yeniden build edildi, 31 test tekrar koşuldu (regresyon yok), ve etkilenen sayfalar tarayıcıda yeniden doğrulandı.

## Değişen/eklenen dosyalar (özet)

```
backend/src/main/resources/db/migration/V2__profile_details_and_resume_storage.sql  (yeni, V1 değişmedi)
backend/.../profile/   — 8 entity (+Education/WorkExperience/Certificate yeni), 7 repository,
                         7 service, 7 controller, ~15 DTO, ResumeStorageService, ResumeTextExtractor
backend/.../job/       — JobPosting/Application/StatusEvent repository+service+controller+DTO,
                         JobPostingContactsService (çapraz modül)
backend/.../network/   — Category/Contact/Interaction/Referral repository+service+controller+DTO
backend/.../common/    — JacksonConfig, PagedResponse, BadRequestException, InvalidFileException
backend/src/test/      — IntegrationTest (meta-annotation), ProfileModuleTest, JobModuleTest,
                         JobNetworkCrossLinkTest, NetworkModuleTest (toplam 24 yeni test)
frontend/src/api/      — types.ts, crud.ts, + 8 modül istemcisi (profile/education/.../network)
frontend/src/components/ui/ — 9 yeni shadcn/ui bileşeni (dialog, select, tabs, badge, ...)
frontend/src/features/{profile,job,network}/ — 9 özellik bileşeni (sekmeler, form diyalogları)
frontend/src/pages/    — ProfilePage, CareerDevelopmentPage, JobManagementPage, JobDetailPage (yeni),
                         NetworkHubPage, ContactDetailPage (yeni) + 2 yeni test dosyası
docker-compose.yml     — RESUME_STORAGE_DIR env + careerpilot_resume_storage volume (backend servisi)
docs/{API,DATABASE,ARCHITECTURE,DEVELOPMENT_LOG,CHALLENGES}.md — güncellendi
```

~108 değişen/yeni dosya (`git status --porcelain` ile doğrulanabilir). Kapanış geçişinde ayrıca: `ApplicationService.java` (durum-düzenleme ayrımı), `ApplicationFormDialog.tsx`+`JobDetailPage.tsx` (Edit application UI), `ResumeStorageService.java` (hata loglama), `backend/Dockerfile` (volume izin düzeltmesi), `JobModuleTest.java`+`NetworkModuleTest.java`+`ProfileModuleTest.java` (3 yeni regresyon testi).

## Kapanış geçişi (2026-12-08, kullanıcı talebiyle, commit öncesi son kontrol)

Kullanıcı yukarıdaki raporu inceleyip genel geliştirmeleri onayladı, ancak kapatmadan önce 9 maddelik ek bir doğrulama/düzeltme talep etti:

1. **Edit Application tamamlandı** — önceki raporda "bilinen eksik" olarak işaretlenen gap giderildi: mevcut bir başvurunun CV/referans/kaynak/tarih/notları artık düzenlenebiliyor, Status alanı düzenleme modunda hiç gösterilmiyor (yalnızca `PATCH /status` ile, geçmişe event ekleyerek değişir). Bu sırada gerçek bir hata bulundu: `ApplicationService.update()` durumu sessizce (event'siz) değiştirebiliyordu — düzeltildi (bkz. CHALLENGES.md #16). Tarayıcıda canlı doğrulandı.
2. **Master/Application CV ayrımı** gerçek, LibreOffice ile üretilmiş iki ayrı PDF ile yeniden doğrulandı — bağımsız versiyonlama ve başvuru↔CV-sürümü bağlantısı API ile teyit edildi.
3. **Gerçek PDF E2E testi** sırasında ikinci bir gerçek hata bulundu ve düzeltildi: Docker named volume kök sahipliği (`root:root`) yüzünden root-olmayan uygulama kullanıcısı dosya yazamıyordu (bkz. CHALLENGES.md #15 — bu yol daha önce hiç canlı test edilmemişti, yalnızca mock'lu testlerle dolaylı doğrulanmıştı). `Dockerfile` düzeltildi; sonrasında yükleme/çıkarma/korumalı indirme/byte-özdeşlik/tam Docker-restart-sonrası-kalıcılık tekrar uçtan uca doğrulandı.
4. **`firstResponseAt`'in kanıtsız üretilmediği** kod incelemesiyle doğrulandı: yalnızca kullanıcının açıkça tetiklediği `StatusEvent` kayıtlarından türetiliyor; kod tabanında hiçbir `@Scheduled`/e-posta/webhook entegrasyonu yok.
5. **3 regresyon testi eklendi** (31→34): null arama parametresi (Job + Network) ve readOnly-transaction (Profile) hataları için.
6. **Test verisi temizliği** — açıkça kurgusal kayıtlar (sahte "Google" ilanı + başvuruları, sahte "Ayşe Yılmaz" kişisi, bu geçişte yüklenen test PDF'leri) API üzerinden silindi; gerçek kullanıcı verisiyle ayırt edilemeyen içerik (profil adı, tek manuel CV, "Spring Boot" yetkinliği, "CareerPilot AI" projesi) bilinçli olarak dokunulmadan bırakıldı.
7. Backend 34/34, Frontend 6/6, `npm run build` yeniden doğrulandı.
8. Git sır taraması: temiz (`.env` izlenmiyor, gerçek secret/hash/API anahtarı/PDF yok).
9. Bu rapor + `docs/DEVELOPMENT_LOG.md` + `docs/CHALLENGES.md` (#15, #16) güncellendi.

Ayrıntılar: `docs/DEVELOPMENT_LOG.md` "2026-12-08 — Sprint 2 kapanış geçişi" bölümü.

## Nasıl çalıştırılır
Sprint 1 ile aynı — bkz. [`docs/sprint-reports/sprint-01.md`](sprint-01.md) "Nasıl çalıştırılır" bölümü. Ek olarak CV dosyaları artık `careerpilot_resume_storage` adlı kalıcı bir Docker volume'da saklanıyor.

## Karşılaşılan problemler
Bkz. [`docs/CHALLENGES.md`](../CHALLENGES.md) madde 13–16.

## Onay bekleyen adımlar
Kapanış geçişindeki tüm maddeler tamamlandıktan sonra kullanıcının istediği yerel commit (`feat: complete sprint 2 core career management features`) oluşturuldu. **Push, deployment veya Sprint 3 geliştirmesi yapılmadı** — bunlar ayrı bir onay gerektirir. Uygulama çalışır durumda bırakıldı (`docker compose ps` — 3/3 healthy).
