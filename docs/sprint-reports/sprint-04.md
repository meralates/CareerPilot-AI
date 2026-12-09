# Sprint 4 Raporu — Dashboard, Career Calendar & Application Insights

**Tarih:** 2026-12-09
**Kapsam:** 4A Smart Dashboard, 4B Career Calendar, 4C Application Insights. Kapsam dışı bırakılanlar (profil tasarımı, Import Skills, CV AI hataları, Job Management UX, öğrenme hedefi iyileştirmeleri, AI kalitesi, history ekranları, genel UI/UX cilası) **yapılmadı**.
**Durum:** Geliştirme tamam, yerel çalışır durumda. **Commit/push/deployment yapılmadı — onay bekleniyor.**

## 1. Teslim edilenler

| Modül | Backend | Frontend |
|---|---|---|
| Dashboard | `GET /api/dashboard` (`DashboardService`) | 5 özet kartı, 7 bölüm, hızlı aksiyonlar, deterministik "Next up" |
| Calendar | `GET /api/calendar`, `/upcoming`, manuel `events` CRUD (`CalendarService`) | aylık ızgara, önceki/sonraki/bugün, seçili gün, yaklaşan, tür filtreleri, etkinlik formu, kaynak kayda bağlantı |
| Insights | `GET /api/insights` (`InsightsCalculator`) | 7 metrik, 6 grafik, 4 filtre, boş/yetersiz-veri/hata/yükleme durumları |
| Job (değişen) | durum değişikliğine `responseSource` + `scheduledAt`, `.../schedule` uç noktası | `StatusChangeDialog`, `ScheduleInterviewDialog`, geçmişte "Company response" rozeti |

## 2. Mimari kararlar

- **V7 migration** (bkz. DATABASE.md): `status_event.response_source`, `status_event.scheduled_at`, `calendar_event` genişletmesi (tür, saat, ilan/kişi FK `ON DELETE SET NULL`). Yeni takvim/insights tablosu **yok**.
- **Query-time aggregation korundu**: otomatik takvim olayı hiçbir yere kopyalanmaz; kaynak değişince/silinince takvim kendiliğinden doğru olur, yinelenme mümkün değildir (kararlı kaynak-önekli `id`).
- **Saat dilimi**: tek `Clock` bean'i (Europe/Istanbul). Saf tarih alanları (`LocalDate`) olduğu gibi kalır; yalnızca anı olan mülakat zamanı İstanbul gününe çevrilir. Frontend'te `lib/istanbul.ts`.
- **Ortak kural kaynakları**: `FollowUpService` (takip "pending/completed"), `ActiveRoadmapProvider` (aktif roadmap, profil oluşturmaz).
- **Sprint 3D transaction dersi**: tüm okuma servisleri `readOnly`, hiçbirinde yazma yok; `getOrCreateProfile()` kullanılmadı; silme davranışı `NonTransactionalIntegrationTest` ile doğrulandı.

## 3. Insights hesap tanımları (pay/payda açık)

| Metrik | Tanım |
|---|---|
| Total | Filtrelenmiş, `status <> SAVED` başvurular |
| Active | Güncel durum APPLIED / ASSESSMENT / INTERVIEW |
| **Response Rate** | ≥1 `COMPANY_RESPONSE` kaydı olan başvuru ÷ Total. Kullanıcının kendi güncellemeleri (`USER_UPDATE`) ve otomatik "başvurunuz alındı" (`AUTO_ACKNOWLEDGEMENT`) **sayılmaz** |
| **Interview Rate** | Durum geçmişinde ≥1 INTERVIEW kaydı olan başvuru ÷ Total |
| Offer / Rejection Count | Geçmişinde ≥1 OFFER / REJECTED kaydı olan başvuru sayısı |
| Avg Response Time | başvuru tarihi (`appliedDate`, yoksa ilk APPLIED kaydı) → ilk `COMPANY_RESPONSE` günü; negatifler atlanır |
| Funnel | Applied (=Total) → Assessment → Interview → Offer; her aşama **geçmişte o duruma gelmiş** başvuru sayısı, güncel durumdan varsayım yok, aşamalar arası sıra varsayılmaz |
| Etkin başvuru tarihi (filtre/zaman serisi) | `appliedDate` → ilk APPLIED kaydı günü → ilk SAVED-dışı kayıt → oluşturulma günü (İstanbul) |
| Küçük örnek (kapanış onayıyla güncellendi) | Payda 0 → oran `null`, arayüz "Not enough data yet". Payda 1-2 → **gerçek oran** pay/payda ile ("1 of 2 applications") ve "Small sample size" uyarısıyla gösterilir (`smallSample=true`). Average Response Time: örnek 0 → ortalama yok; ≥1 → ortalama + "Based on N company response(s)" (1-2 için uyarı). `sufficientData` = örnek ≥ 3. Sıfıra bölme yok |

Zaman serisi: veri aralığı ≤120 gün ise haftalık, değilse aylık; boşluklar sıfırla doldurulur. Seniority grafiği veri yoksa hiç gösterilmez.

## 4. Test sonuçları (gerçek)

| Test | Sonuç |
|---|---|
| Backend (`./mvnw test`, izole `careerpilot_test` DB) | **149/149** (kapanışta tekrar çalıştırıldı; küçük örnek testi yeniden yazıldı, sayı aynı) (önce 126; +23: `InsightsCalculatorTest` 9, `CalendarModuleTest` 7, `DashboardAndInsightsModuleTest` 6, `CalendarSourceDeletionRegressionTest` 1 [non-transactional]; `JobModuleTest`'te 2 beklenti bilerek güncellendi) |
| Frontend (`vitest run`) | **57/57** (önce 32; +25: `istanbul` 4, `DashboardPage` 3, `CalendarPage` 5, `InsightsPage` 7, `StatusChangeDialog` 3, `ScheduleInterviewDialog` 2, `EventFormDialog` 2; kapanışta CPU yükü altında 4 ardışık tam çalıştırma geçti) |
| `npm run build` (tsc + vite + PWA) | Başarılı |
| Docker | `docker compose build backend frontend` + `up -d`; 3/3 ayakta; `/actuator/health` UP; `/api/dashboard` yetkisiz → 401; Flyway V7 uygulandı |
| Gerçek veri | Satır sayıları öncesi/sonrası birebir aynı (user_profile 1, resume 1, skill 4, contact 3, roadmap 1, roadmap_task 6, diğerleri 0); `pg_dump` yedeği alındı |
| Hassas veri taraması | `.env` değerleri (API anahtarı, JWT secret, parola hash'i) değişen/yeni dosyalarda **bulunmadı**; `.env` izlenmiyor; sahte JWT/anahtar kodda yok |
| AI maliyeti | **0** — hiçbir OpenRouter çağrısı yapılmadı |

Senaryo kapsamı: boş veri; SAVED hariç tutma; geri dönüş/mülakat oranı payı-paydası; sıfıra bölme/yetersiz örnek; tarih/kaynak/rol/durum filtreleri; durum geçmişinden funnel (şu an REJECTED ama geçmişte INTERVIEW); otomatik etkinliklerin doğru kaynaktan gelmesi; manuel CRUD ve doğrulama; İstanbul gün sınırları (21:30Z→ertesi gün 00:30, 31 Aralık 23:59 / 1 Ocak 00:00); ay ve yıl geçişi; kaynak değişimi/silinmesi; yinelenme olmaması; yetkisiz erişim (3 uç nokta grubu için 401); roadmap ilerlemesi (1/3 → %33); yaklaşan tarihlerin sıralanması.

## 5. Tarayıcı doğrulaması

Geçici izole veritabanı + yerel backend (8081) + geçici vite (5174) ile **tamamen kurgusal** veriyle yapıldı; sonra veritabanı, süreçler ve geçici dosyalar silindi. Doğrulananlar: Dashboard sayıları ve bölümleri backend ile tutarlı; Calendar ayın ızgarası, seçili gün, yaklaşan, tür renkleri ve kaynak bağlantıları; Insights metrikleri elle doğrulandı (4/6 geri dönüş — kullanıcı güncellemesi ve otomatik bildirim hariç; 3/6 mülakat); durum diyaloğundan girilen İstanbul `00:30` mülakatı `2027-01-01T21:30:00Z` olarak saklandı ve takvimde 2 Ocak 00:30'da göründü (gün kayması yok); **375px mobil görünümde yatay taşma yok** (Dashboard, Calendar, Insights). Gerçek (Docker) uygulamaya giriş yapılmadı (gerçek parola kullanılmaz); orası backend sağlık, 401 ve migration/sayım kontrolleriyle doğrulandı.

## 6. Bilinen eksikler ve sınırlamalar (dürüst liste)

- Geçmiş durum kayıtları `USER_UPDATE` olduğundan, mevcut kayıtlar için Response Rate 0 görünür; yeni güncellemelerde kullanıcı "Response from the company" seçmelidir (arayüz bunu açıklar). Şu an gerçek veride 0 başvuru olduğu için pratik etkisi yok.
- Mülakat zamanı yalnızca INTERVIEW durum kayıtlarında tutulur (ASSESSMENT tarihi yok).
- Dashboard "Learning Progress" **roadmap görev ilerlemesidir**; roadmap yoksa `—` gösterilir, beceri seviyelerinden yüzde uydurulmaz.
- Hızlı aksiyonlar yalnızca ilgili sayfaya gider (ör. "Add Job" `/jobs`'a), diyalogu otomatik açmaz (Job Management UX kapsam dışıydı).
- Frontend'te `StatusChangeDialog`, `ScheduleInterviewDialog`, `EventFormDialog` için ayrı bileşen testi yok (davranış tarayıcıda ve uçtan uca backend testleriyle doğrulandı).
- Frontend `datetime-local` → anı dönüşümü sabit `+03:00` kullanır (Türkiye 2016'dan beri yaz saati uygulamıyor); kural değişirse `lib/istanbul.ts` güncellenmelidir.
- Grafik tick etiketleri dar ekranda iki satıra bölünebilir (okunaklı, kozmetik).
- (Kapanışta çözüldü) `CvOptimizerSection.test` kırılganlığı: kök neden bulundu ve giderildi (CHALLENGES #31). Dialog bileşen testleri de eklendi.
- Gerçek PWA kurulumu/offline davranışı bu sprintte ayrıca test edilmedi; yalnızca mobil viewport emülasyonu yapıldı.

## 7. Kullanıcı onayı bekleyen kararlar

1. **V7 şema değişikliği** (yukarıda) — kalıcı bir veri modeli kararı; migration gerçek DB'ye zaten uygulandı (eklemeli, geri dönüşü mümkün, yedek `pg_dump` alındı).
2. **Geri dönüş semantiği**: Response Rate yalnızca açıkça işaretlenen şirket geri dönüşlerini sayar (bu, eski `firstResponseAt` davranışını değiştirir).
3. **Modül bağımlılık yönü**: `insights → profile, analysis` ve `calendar → profile` (salt okunur). `CLAUDE.md`'deki bağımlılık satırı henüz güncellenmedi — onayınızla güncellenecek.
4. **Asgari örnek eşiği 3** ve haftalık/aylık geçiş eşiği 120 gün.

## 8. Değişen/eklenen başlıca dosyalar

Backend: `db/migration/V7__dashboard_calendar_insights.sql`; `calendar/*` (Service, Controller, Repository, DTO'lar, genişletilmiş `CalendarEvent`); `insights/*` (`InsightsCalculator`, `ApplicationFacts`, `ApplicationInsightsService`, `DashboardService`, controller'lar, DTO'lar); `network/FollowUpService`; `roadmap/ActiveRoadmapProvider`; `common/TimeConfig`; `job/*` (`ResponseSource`, `StatusEvent`, `ApplicationService`, DTO'lar, repository sorguları). Frontend: `pages/{Dashboard,Calendar,Insights}Page.tsx`, `features/{calendar,insights,dashboard}/*`, `features/job/{StatusChangeDialog,ScheduleInterviewDialog}.tsx`, `lib/istanbul.ts`, `api/{dashboard,calendar,insights}.ts`, `index.css` (chart token'ları). Testler ve dokümanlar yukarıdaki tablolarda.
