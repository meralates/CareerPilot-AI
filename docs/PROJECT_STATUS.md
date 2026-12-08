# Proje Durumu (son güncelleme: 2026-12-08)

Bu dosya, bir sonraki Claude oturumunun kaldığımız yerden hızlıca devam edebilmesi için tutulur. Ayrıntılar için `docs/sprint-reports/`, `docs/DEVELOPMENT_LOG.md`, `docs/CHALLENGES.md`, `CLAUDE.md`'ye bakın — bu yalnızca bir özet/indeks.

## Nerede kaldık

**Sprint 2 (Core Features) tamamlandı ve yerel olarak commit edildi** (`feat: complete sprint 2 core career management features`). **Sprint 3'e henüz başlanmadı.** Push/deployment yapılmadı — hepsi kullanıcı onayı bekliyor.

## Tamamlanan özellikler

- **Sprint 1**: Spring Boot 4.0.10/Java 21 backend, React/TS/Vite frontend, PostgreSQL+Flyway, JWT auth (tek kullanıcı), Docker Compose, "Sage & Sand" tasarım sistemi (`docs/DESIGN_SYSTEM.md`).
- **Sprint 2A — Personal Workspace**: Profil, Education/WorkExperience/Certificate CRUD, Master CV ve Application CV'nin bağımsız versiyonlanması (PDFBox metin çıkarma + manuel giriş fallback'i), Developer Portfolio (proje↔yetkinlik çoka-çok), Skill/Learning Tracker.
- **Sprint 2B — Job & Application**: İş ilanı CRUD+arama, 7 sabit durumlu (serbest sıralı) başvuru takibi, tarihli durum geçmişi, `firstResponseAt`/`interviewDates` türetimi.
- **Sprint 2C — Network Hub**: Kişi/kategori/etkileşim/referans CRUD, aynı-şirket↔iş ilanı çapraz bağlantısı, kişi↔başvuru referans bağlantısı, **Edit Application** (CV/referans/kaynak/tarih/not sonradan düzenlenebilir, durum yalnızca ayrı PATCH ile değişir).
- **31 REST uç noktası**, tam liste: `docs/API.md` veya canlı `http://localhost:8080/v3/api-docs`.

## Mevcut teknik durum

- **Backend testleri**: 34/34 geçiyor (`cd backend && source ../.env && JAVA_HOME=$(/usr/libexec/java_home -v 21) ./mvnw test`).
- **Frontend testleri**: 6/6 geçiyor, `npm run build` başarılı (tip kontrolü dahil).
- **Docker**: `docker compose ps` → 3/3 healthy (postgres/backend/frontend). Uygulama çalışır durumda bırakıldı.
- **Veritabanı**: V1 (Sprint 1 şeması) + V2 (`V2__profile_details_and_resume_storage.sql`, Sprint 2 — Education/WorkExperience/Certificate tabloları, Skill/Project/Resume/JobPosting ek sütunları, 5 varsayılan network kategorisi). V1 **hiç değiştirilmedi**.
- **CV depolama**: Adlandırılmış Docker volume (`careerpilot_resume_storage` → `/data/resumes`), yalnızca kimlik doğrulamalı `GET /api/resumes/{id}/file` ile erişilir. `backend/Dockerfile`'da volume izin düzeltmesi var (bkz. CHALLENGES.md #15) — bu olmadan root-olmayan container kullanıcısı dosya yazamaz.
- **Gerçek veri**: Tek kullanıcı profili (ad/hedef pozisyon), 1 manuel-giriş Master CV, 1 "Spring Boot" yetkinlik kaydı, 1 "CareerPilot AI" proje kaydı — bunlar E2E test sırasında girildi ama gerçek kullanıcı içeriğiyle örtüştüğü için bilinçli olarak silinmedi. İş ilanı/başvuru/network kişisi tabloları şu an **boş** (test verileri temizlendi).

## Bilinen gap'ler / Sprint 3'e devreden açık noktalar

- AI modülü (`com.careerpilot.ai`) implementasyonu yok — yalnızca `package-info.java`. `OPENROUTER_MODEL` ortam değişkeni henüz boş; Sprint 3 başlamadan önce kullanıcı onayına sunulacak (bkz. CLAUDE.md "Açık kararlar").
- `analysis`, `calendar`, `insights`, `roadmap` modülleri yalnızca entity/package-info seviyesinde (Sprint 3 kapsamı).
- CV/ilan metninden AI ile otomatik ayrıştırma (eğitim/deneyim/proje/beceri) yapılmıyor — şu an yalnızca manuel giriş + doğrulama var (bilinçli, Sprint 3'e ertelendi).

## Sprint 3 hazırlık durumu

Sprint 3'e başlamadan önce netleşmesi gereken: OpenRouter model seçimi + token bütçesi (kullanıcı onayı gerekir — bkz. CLAUDE.md). Veri modeli (`JobAnalysis`, `Requirement`, `Preparation`, `Roadmap`, `RoadmapTask` entity'leri) Sprint 1'den beri hazır; yalnızca repository/service/controller katmanları ve AI client implementasyonu eksik.

## Önemli hatırlatmalar

- Kullanıcının gerçek şifresi hiçbir zaman bilinmez/istenmez — canlı backend testleri için `APP_JWT_SECRET` ile yerel olarak üretilen bir test JWT'si kullanılır (`sub: "admin"`, bkz. `.env`'deki `APP_AUTH_USERNAME`).
- Commit/push/deployment için her zaman açık kullanıcı onayı gerekir.
- Sage & Sand tasarım sistemi tüm yeni modüllerde korunmalı — ham hex/renk değeri yok, yalnızca `index.css` token'ları.
- Flyway migration'ları asla değiştirilmez, yalnızca yeni `V{n}__...sql` eklenir.
