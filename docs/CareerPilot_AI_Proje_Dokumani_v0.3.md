# CareerPilot AI
**AI destekli kişisel kariyer yönetimi ve profesyonel network platformu**

> ÜRÜN & YAZILIM GEREKSİNİMLERİ / v0.3
> PWA • Geliştirme hedefi: 10 Aralık 2026 • Revizyon taslağı
>
> Kaynak: `CareerPilot_AI_Proje_Dokumani_v0.3.docx` (bu dosya, okunabilirlik için oluşturulmuş Markdown kopyasıdır; esas doküman `.docx` dosyasıdır).

---

## 1. Projenin amacı

İş arayan yazılımcının yalnızca ilanlarını değil, başvuru hazırlığını, profesyonel bağlantılarını, teknik portföyünü ve öğrenme sürecini tek bir platformdan yönetmesini sağlamak. Veriye dayalı karar desteği sunmak ve kişisel kariyer stratejisini geliştirmek.

| Ürün ekseni | Çözülen ihtiyaç |
|---|---|
| **Find** | İlan ve başvuru takibi; network ve referans fırsatları. |
| **Prepare** | İlana özel CV önerileri ve konu bazlı mülakat hazırlığı. |
| **Develop** | Teknik portföy, dereceli yetkinlikler ve öğrenme yol haritası. |
| **Analyze** | Başvuru sonuçları, yetkinlik talebi ve yaklaşan tarihler. |

### Hedef kullanıcı ve ürün sınırı

İlk kullanıcı iş arayan yeni mezun yazılım mühendisi. Tek kullanıcıya odaklanan responsive web + PWA; masaüstünde detaylı analiz, telefonda günlük takip. Mağaza yayını gerekmez. 10 Aralık çalışan demo hedefidir; ödevin paylaşılan teslim tarihi 12 Aralık saat 12.00 olarak ayrı tutulur.

### İçindekiler

| Bölüm | Sayfa |
|---|---|
| 1. Amaç ve kapsam | 1 |
| 2. Profil, portföy ve yetkinlik yönetimi | 2 |
| 3. İlan, başvuru ve AI hazırlık araçları | 3 |
| 4. Network Hub, takvim ve başvuru istatistikleri | 4 |
| 5. Kariyer analizi, dashboard ve kullanıcı akışları | 5 |
| 6. Teknik mimari ve veri ilişkileri | 6 |
| 7. Kalite, güvenlik ve kabul kriterleri | 7 |
| 8. Sprint planı ve teslim | 8 |

---

## 2. Profil, portföy ve yetkinlikler

### FR-02 | Profil ve CV yönetimi

- Master CV: PDF yükleme, metin çıkarma ve AI ile eğitim, deneyim, sertifika, proje ve beceri ayrıştırma. Çıkarılan bilgiler kullanıcı tarafından doğrulanıp düzenlenir.
- Manuel profil oluşturma ve hedef pozisyon tanımlama. Okunamayan PDF için manuel metin girişi; CV güncellenince ilişkili analizlerin güncelliği işaretlenir.
- Application CV: ilana özel gönderilecek CV ayrı yüklenir; başvuruyla ilişkilendirilir ve Master CV otomatik değiştirilmez.

### FR-11 | Developer Portfolio

| Alan | İçerik |
|---|---|
| Temel bilgiler | Proje adı, açıklama, durum, teknoloji yığını. |
| Mühendislik | Mimari, bireysel sorumluluklar, teknik zorluklar ve çözüm kararları. |
| Kanıt | GitHub, demo / canlı ürün bağlantısı, ilgili yetkinlikler. |

Proje ekleme, düzenleme, silme ve detay görüntüleme. AI, ilan analizi ve hazırlık önerilerinde doğrulanmış proje kanıtlarını kullanır; kullanıcı adına gerçek olmayan başarılar oluşturmaz.

### FR-12 | Skill Management & Learning Tracker

Her teknik yetkinlik için mevcut seviye, hedef seviye, öğrenme durumu, kaynaklar, kişisel notlar ve pratik proje bağlantıları tutulur. Kullanıcı gelişimini kendisi günceller; tamamlanan görev otomatik olarak uzmanlık anlamına gelmez.

| Seviye | Yetkinlik tanımı |
|---|---|
| 0 · Not Started | Henüz bilgim yok. |
| 1 · Beginner | Temel kavramları biliyorum. |
| 2 · Elementary | Basit örnekler geliştirebiliyorum. |
| 3 · Intermediate | Bağımsız olarak projede kullanabiliyorum. |
| 4 · Advanced | Karmaşık problemleri çözebiliyorum. |
| 5 · Expert | İleri düzey tasarım ve optimizasyon yapabiliyorum. |

> MVP: seviye ve hedef güncelleme, öğrenme notu/kaynağı ve tamamlanma durumu. Ayrıntılı zaman serisi ve gelişim grafiği sonraki iterasyona bırakılabilir.

---

## 3. İlan, başvuru ve AI hazırlık

### FR-03 | İş ilanı ve başvuru yönetimi

Şirket, pozisyon, kıdem, lokasyon, çalışma modeli, URL, tam ilan metni, varsa maaş ve son başvuru tarihi kaydedilir. Başvuru kaydında kaynak (LinkedIn, kariyer sitesi, network, doğrudan CV vb.), başvuru tarihi, kullanılan CV, referans, durum, ilk geri dönüş ve mülakat tarihleri, notlar tutulur.

Durumlar: Saved, Applied, Assessment, Interview, Offer, Rejected, Withdrawn. Geçişler zorunlu sıraya bağlı değildir; tarihli durum geçmişi korunur. Liste, arama ve filtreleme temel; Kanban opsiyoneldir.

### FR-04 | AI CV–ilan uyumluluk analizi

- AI gereksinimleri teknik beceri, deneyim, eğitim ve dil olarak ayrıştırır; zorunlu / tercih sebebi / belirtilmemiş ayrımını ve kaynak metin kanıtını saklar.
- Teknik maddeler karşılanıyor, kısmen, eksik veya doğrulanamadı olarak işaretlenir; CV, portföy ve yetkinlik kanıtları gösterilir. İlanda seviye belirtilmemişse seviye uydurulmaz.
- Backend puanı hesaplar; zorunlu deneyim, eğitim ve dil koşulları ayrı gösterilir. Sonuç, işe alım olasılığı veya garantisi değildir.

> Önerilen formül: zorunlu teknik ağırlık 2; diğerleri 1. Karşılanıyor = 1, kısmen = 0,5, eksik = 0. Teknik puan = 100 × ağırlıklı karşılanma toplamı / değerlendirilen ağırlık toplamı. Doğrulanamayanlar ayrıca gösterilir; kapsama oranı belirtilir, yeterli kanıt yoksa puan verilmez.

### FR-09 | AI CV Optimizer

- İlanı seç → göndermeyi planladığın Application CV'yi yükle → AI önerilerini görüntüle. Eksik vurgu, ilgili proje/teknoloji, gereksiz içerik ve örnek ifade önerileri sunulur.
- Sadece gerçek deneyimlere dayalı öneri; CV otomatik değiştirilmez. Kullanıcı düzeltir ve göndereceği sürümü kaydeder. MVP içerik önerisi sunar; görsel ATS garantisi veya CV tasarım editörü yoktur.

### FR-10 | Interview Preparation

İlana ve kullanıcı profiline özel çalışma rehberi: konu başlıkları, alt konular, öncelik, dikkat edilecek noktalar ve mülakatta anlatılabilecek projeler. Hazırlık kaydedilir ve tekrar açılabilir. Soru bankası, cevap puanlama ve canlı mülakat simülasyonu kapsam dışıdır.

### Opsiyonel | AI Cover Letter

İlan ve doğrulanmış profil üzerinden kısa ön yazı önerisi. Çekirdek işlevler tamamlanırsa eklenir; teslim kriteri değildir.

---

## 4. Network, takvim ve istatistikler

### FR-05 | Network Hub

Tüm kişiler merkezi arşivde tek kayıttan yönetilir; birden fazla kategoriye atanabilir. Arama, filtreleme, ekleme/düzenleme/silme, iletişim geçmişi, referans ve takip tarihleri tutulur.

| Kategori | Kapsam |
|---|---|
| Doğuş Üniversitesi mezunları | Öncelikli mezun ağı; üniversite kullanıcıya göre değişebilir. |
| Eski iş ve staj bağlantıları | Yöneticiler, mentorlar, eski çalışma arkadaşları. |
| Kişisel tanıdıklar | Arkadaş ve kişisel çevre. |
| Sektörel bağlantılar / İK | Developer, team lead, CTO, recruiter ve HR. |
| Eğitim ve etkinlikler / diğer | Eğitmenler, eğitim arkadaşları, özel kategoriler. |

Zorunlu alanlar: ad soyad, kategori ve iletişim durumu. Opsiyonel: şirket, unvan, üniversite, mezuniyet yılı, LinkedIn, e-posta, telefon ve notlar. İletişim durumu ve referans durumu ayrı tutulur; tarihli görüşmeler kaydedilir.

İlan detayında aynı şirkette kayıtlı kişiler gösterilir; kullanıcı bağlantıyı başvuruya ilişkilendirebilir. Değiştirilebilir network hedefleri (ör. 100 mezun) planlanır; ayrıntılı hedef grafikleri opsiyoneldir. LinkedIn taraması ve otomatik mesaj gönderimi yoktur.

### FR-13 | Career Calendar

Başvuru son tarihleri, mülakatlar, network takipleri ve öğrenme hedefleri ilgili modüllerden otomatik yansır. Manuel etkinlik ekleme, yaklaşan ve geçmiş tarihleri görüntüleme, tür bazlı filtreleme. MVP: tarih sıralı gündem ve dashboard uyarısı; aylık görünüm, harici takvim ve push bildirimi sonraki önceliktir.

### FR-14 | Application Insights

| Metrik | Hesaplama kuralı |
|---|---|
| Başvuru / geri dönüş / mülakat / teklif | Seçilen dönemdeki başvuru kohortu; her başvuru bir kez sayılır. |
| Geri dönüş ve mülakat oranı | İlgili aşamaya ulaşan benzersiz başvurular / toplam başvuru. |
| Ortalama dönüş süresi | İlk geri dönüş tarihi − başvuru tarihi; yanıt gelen kayıtlar. |
| Kaynak, kıdem, CV, referans | Kayıt sayısı ve oran; eksik bilgi ayrı gösterilir. |

> Geri dönüş: otomatik alındı onayı hariç kaydedilmiş gerçek yanıt (olumlu veya olumsuz). Sıfır paydada "veri yok"; küçük örneklemler neden-sonuç kanıtı değildir. İlk sürüm temel sayılar ve kaynak kırılımı; CV sürümü karşılaştırması sonraki öncelik.

---

## 5. Kariyer analizi ve kullanıcı akışları

### FR-06 | Toplu ilan ve yetkinlik analizi

Kaydedilmiş ilan analizlerinden normalize edilmiş teknoloji sıklığı, zorunlu/tercih ayrımı, kıdem ve hedef pozisyon filtreleri; mevcut ve eksik beceriler gösterilir. Bir ilan içindeki aynı teknoloji bir kez sayılır. 25 ilanlık ödev veri seti desteklenir; sonuç yalnızca seçilen ilanları temsil eder.

### FR-07 | AI kariyer yol haritası

Talep sıklığı, kişisel seviye ve hedef rol üzerinden öncelikli becerileri belirle; altı aylık hedefler, aylık çalışma konuları ve pratik proje önerileri üret. Plan kaydedilir, görevler işaretlenir; kullanıcı onayıyla yeni yetkinlikler profile yansır. Eğitim profesyonel deneyim şartını otomatik karşılamaz.

### FR-01 | Dashboard ve FR-08 | PWA

Başvuru istatistikleri, son analizler, yaklaşan tarihler, network takipleri ve öğrenme öncelikleri tek ekranda. Responsive web, manifest, ikon, standalone kurulum, statik dosya cache ve bağlantı yok uyarısı. Hassas API yanıtları offline cache'e alınmaz; tam offline veri yönetimi yoktur.

### Temel kullanıcı akışları

| Akış | Adımlar / çıktı |
|---|---|
| Profil ve portföy | Master CV veya manuel profil → bilgileri doğrula → proje ve beceri kaydet. |
| İlan ve başvuru | İlan kaydet → AI analiz (isteğe bağlı) → CV önerisi → başvuru ve durum geçmişi. |
| Mülakat hazırlığı | İlanı seç → profil ve portföy bağlamı → öncelikli çalışma rehberi. |
| Network | Kişi ekle → kategorile → görüşme ve takip tarihi → ilgili şirket / ilan eşleşmesi. |
| Gelişim | İlanları analiz et → beceri dağılımı → eksikler → yol haritası → ilerleme güncelle. |
| Takvim ve performans | Tarih ve durum kayıtları → gündem → istatistikler → iş arama stratejisini gözden geçir. |

### Sayfa yapısı

Dashboard · My Profile (CV, Portfolio) · Job Management (ilanlar, başvurular, analiz, CV Optimizer) · Network Hub · Career Development (skills, öğrenme, roadmap, mülakat hazırlığı) · Career Calendar · Application Insights · Settings. Masaüstünde sidebar, mobilde daraltılmış navigasyon.

---

## 6. Teknik mimari ve veri ilişkileri

### Önerilen teknoloji yığını

| Katman | Teknoloji |
|---|---|
| Frontend / PWA | React, TypeScript, Vite, Tailwind CSS, shadcn/ui, Recharts, Vite PWA Plugin. |
| Backend | Java 21, Spring Boot, modüler monolit, REST, Spring Data JPA, OpenAPI. |
| Veri / CV | PostgreSQL; Apache PDFBox (metin çıkarma). |
| AI | OpenRouter API, konfigüre edilebilir model; şema doğrulama ve analiz cache. |
| Geliştirme / teslim | Claude, GitHub, Docker, Railway (korumalı dağıtım önerisi). |

### Mimari akış

| İstemci | Uygulama | Harici / veri |
|---|---|---|
| Responsive web + PWA | Spring Boot REST API → modüller | PostgreSQL |
| Profil / ilan / analiz | AI orkestrasyonu → yapılandırılmış sonuç | OpenRouter API |
| PDF yükleme | PDFBox → gerekli metin → kullanıcı onayı | CV / profil sürümü |

İş kuralları backend'de çalışır. AI gereksinim çıkarma, CV önerileri, mülakat rehberi ve yol haritası üretir; puanlama, sayım, takvim ve CRM deterministik backend işlemleridir.

### Önerilen veri modeli

| Varlık grubu | İlişki / amaç |
|---|---|
| UserProfile, Resume, Skill, Project | Profil ve CV sürümleri; proje–beceri ilişkileri; hedef/mevcut seviye. |
| JobPosting, Application, StatusEvent | İlan, başvuru, CV sürümü, kaynak, durum geçmişi ve tarihler. |
| JobAnalysis, Requirement, Preparation | Profil/ilan sürümü, analiz maddeleri, CV önerisi ve mülakat rehberi. |
| Contact, Category, Interaction, Referral | Çoktan çoğa kategoriler, görüşmeler ve başvuru bağlantıları. |
| Roadmap, RoadmapTask, CalendarEvent | Gelişim görevleri, manuel tarihler; otomatik gündem kaynak kayıtlarından. |

> Nihai ERD ve endpoint sözleşmeleri sprint 1'de netleşir. Aynı analiz, ilan/profil/CV sürümü ve model/istem şablonu değişmedikçe yeniden kullanılır. CV Optimizer girdisi Application CV sürümünü de içerir.

---

## 7. Kalite ve kabul kriterleri

### Non-functional requirements (NFR)

| ID / konu | Gereksinim |
|---|---|
| NFR-01 / Güvenlik | Yerel demo veya korumalı erişim; herkese açık dağıtımda kimlik doğrulama ve veri erişim kontrolü zorunlu. |
| NFR-02–03 / Performans ve AI maliyeti | Filtreleme, tekrar analizi önleme, minimum bağlam, timeout, token kaydı mümkünse. |
| NFR-04 / Bakım | Modüler kod, konfigürasyon, OpenAPI ve README. |
| NFR-05–06 / UX | Responsive; boş, yükleniyor ve hata durumları. |
| NFR-07–08 / Güvenilirlik | Validasyon, AI şema ve hata yönetimi; kritik kurallarda otomatik test. |
| NFR-09 / Gizlilik | AI'ye gerekli CV verisi; iletişim bilgileri çıkarılır, loglanmaz; silme desteği. PDF tür ve boyut kontrolü. |
| NFR-10 / Taşınabilirlik | Docker ile yerel çalışma; anahtarlar yalnızca backend ortam değişkeninde. |

### 10 Aralık için çekirdek kabul kriterleri (P0)

- PDF veya manuel profil kaydı; en az bir portföy projesi, beceri seviyeleri ve öğrenme hedefi kaydedilip yeniden görüntülenir.
- Bir gerçek ilan analizi teknik puan, kanıt ve zorunlu koşulları ayrı verir. İlgili CV için öneri ve konu bazlı mülakat rehberi oluşturulabilir.
- Başvuru durumu/tarihi ve kaynak kalıcıdır. Network kişileri kategorilenir, iletişim ve şirket bağlantısı gösterilir.
- Toplu ilan analizi, basit kariyer planı, yaklaşan tarih gündemi ve temel başvuru istatistikleri gerçek kayıtlarla çalışır.
- Masaüstü ve telefon görünümü; PWA kurulum kontrolü. AI hata durumunda kayıt işlemleri çalışır; GitHub README ve güvenli demo hazırdır.

### P1 / sonraki iterasyon

Kanban, aylık takvim, ayrıntılı CV karşılaştırması, öğrenme grafikleri, network hedef grafikleri, AI Cover Letter, dark mode, iki dil ve maliyet paneli. Otomatik ilan tarama, mesajlaşma, e-posta entegrasyonu, çok kullanıcılı üyelik, mikroservis, RabbitMQ, Redis, RAG ve tam offline senkronizasyon kapsam dışıdır.

> P0'daki tüm işlevler temel düzeyde hedeflenir. Öncelik sırası ve süre riski sonraki sayfadadır; eksik işlev çalışan özellik gibi sunulmaz.

---

## 8. Sprint planı ve teslim

Hedef: 10 Aralık 2026 akşamı çalışan demo. 7 Aralık akşamından başlayan dört iş paketi; sprintler takvim gününe değil bağımlılık ve teslim çıktısına göre ayrılmıştır. Tek geliştirici + Claude desteği varsayılmıştır.

| Sprint / zaman | İş paketi ve tamamlanma ölçütü | Saat |
|---|---|---|
| S1 · Altyapı (7 Ara akşamı–8 Ara sabahı) | Repo, Spring Boot/React, DB şeması, API ve responsive iskelet; erişim yaklaşımı. Çıktı: yerel çalışan uygulama. | 5–6 |
| S2 · Temel kayıtlar (8 Ara–9 Ara sabahı) | Profil/PDF metni, beceri ve portföy, ilan/başvuru, Network Hub; tarih ve durum kayıtları. Çıktı: kalıcı uçtan uca kayıt akışları. | 8–9 |
| S3 · AI ve karar desteği (9 Ara–10 Ara sabahı) | Gereksinim çıkarma, puanlama, CV Optimizer, mülakat rehberi, toplu analiz ve sade roadmap; şema doğrulama ve cache. Çıktı: gerçek ilanla AI demo. | 8–9 |
| S4 · Entegrasyon ve teslim (10 Ara) | Dashboard, gündem, temel insights, PWA, kritik testler, README, demo kayıt hazırlığı. Çıktı: güvenli yerel/korumalı demo. | 5–6 |

Toplam çekirdek hedef: 26–30 saat (yüksek tempolu, iyimser tahmin). P1 iyileştirmeleri ayrıca yaklaşık 6–10 saat veya daha fazla gerektirebilir. Önceki geniş kapsam için 42–56 saat öngörülmüştü; bu plan sadeleştirilmiş akışlarla 10 Aralık'a odaklanır. Süreler taahhüt değildir.

### Risk ve kapsam daraltma sırası

- S1–S2 sonunda veri kaydı ve UI iskeleti bitmediyse görsel cilayı ve opsiyonel alanları durdur.
- S3 sonunda ana ilan analizi çalışmıyorsa önce onu ve güvenliği tamamla; CV önerisi ve mülakat rehberini tek analiz çıktısında sadeleştir.
- 10 Aralık'ta süre yetmezse ayrıntılı roadmap düzenleme, kaynak kırılımı ve ileri takvim yerine temel kayıt/gündem göster; ertelenen P0 maddelerini açıkça not et. Güvenlik ve kritik testleri atlama.

### Teslim kontrolü ve açık kararlar

10 Aralık: kod, README, test, PWA ve demo hazır. 11 Aralık: tampon; video, gerçek geliştirme zorlukları, gerekirse düzeltme. 12 Aralık 12.00: Drive/WhatsApp teslimi (ödev takvimine göre). Demoda kişisel verileri maskele. 25 ilanlık analiz ayrı ödevdir; demo için küçük örnek veri seti yeterli.

> Açık kararlar: arayüz dili, kesin AI modeli/token bütçesi, giriş yöntemi, dağıtım ve görsel tasarım. P0/P1 dağılımı ve sprint tahminleri onaya açık öneridir.
>
> **Not (bu Markdown kopyasına eklenmiştir):** Yukarıdaki açık kararlar 2026-12-07 tarihinde karar alıcı ile birlikte netleştirilmiştir — bkz. `docs/decisions/`.
