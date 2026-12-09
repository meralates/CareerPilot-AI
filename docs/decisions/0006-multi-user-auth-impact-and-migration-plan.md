# ADR-0006 — Çok kullanıcılı kimlik doğrulamaya geçiş: etki analizi ve migration planı

**Durum:** ONAYLANDI ve UYGULANDI (2026-12-09). A–E kararları önerildiği gibi; legacy hesap e-postası kullanıcı tarafından verildi. V9 gerçek veritabanına uygulandı: yedek `backups/careerpilot-pre-v9-*.sql`, V9 öncesi/sonrası tablo başına içerik özeti (`backups/content-check.sh`) birebir aynı, hiçbir satır silinmedi/yeniden oluşturulmadı, sahipsiz kök kayıt 0.
**Tarih:** 2026-12-09 (Sprint 5). Ön koşul: ADR-0003 (tek kullanıcılı auth) yerini alır.

## 1. Mevcut durum (kodda/DB'de doğrulandı)

- Auth: `InMemoryUserDetailsManager`, tek kullanıcı (`APP_AUTH_USERNAME` + `APP_AUTH_PASSWORD_HASH` ortam değişkenleri), JWT subject = kullanıcı adı. Kullanıcı tablosu yok.
- `ProfileService.findProfile()` = `userProfileRepository.findAll().findFirst()` → uygulamanın "tek kullanıcısı" örtük olarak *tek `user_profile` satırı*.
- Sahiplik sütunu (`user_profile_id`) olan tablolar: `education, work_experience, certificate, language, project, skill, resume, roadmap`.
- Sahiplik sütunu **olmayan** tablolar: `job_posting, application, status_event, contact, category, contact_category, interaction, referral, calendar_event, job_analysis, requirement, preparation, resume_parse_result, roadmap_task, skill_resource, project_skill`. Bunların bir kısmı üst kaydı üzerinden dolaylı sahiplenir (ör. `application → job_posting`), ama `job_posting`, `contact`, `category`, `calendar_event` **kök** kayıtlardır ve bugün hiçbir sahipleri yoktur: ikinci bir kullanıcı eklense tüm işleri/kişileri görürdü.
- Sızıntı yüzeyleri: (a) `JobPostingRepository`/`ContactRepository`/`CategoryRepository`/`CalendarEventRepository` ve Dashboard/Insights/Calendar sorguları kullanıcı filtresiz; (b) AI önbelleği (`cache_key` — `job_analysis`, `preparation`, `roadmap`, `resume_parse_result`) içerik özetine dayanır, kullanıcıdan bağımsız eşsizlik indeksleri vardır (iki kullanıcının aynı metni aynı önbellek satırını paylaşması mümkün olurdu); (c) `ProfileSnapshotBuilder` tek profile bakar; (d) CV/fotoğraf dosyaları `UUID` adlı tek dizinde — dosyaya yalnızca DB kaydı üzerinden erişildiği için kayıt sahipliği doğru olursa dosya izolasyonu da doğru olur.
- Gerçek veri (Sprint 5 başı): 1 profil, 4 skill, 3 iş deneyimi, 2 eğitim, 4 proje, 1 resume, 1 roadmap (6 görev), 3 contact, 5 category, 1 calendar_event… (satır sayıları yedek öncesi alındı).

## 2. Önerilen tasarım

1. **`app_user` tablosu** (V9): `id`, `email` (UNIQUE, küçük harfe normalize), `password_hash` (BCrypt), `first_name`, `last_name`, `created_at/updated_at`. E-posta doğrulama, OAuth, parola sıfırlama kapsam dışı.
2. **Sahiplik modeli — kök kayıtlara `owner_id`:** `user_profile.user_id` (UNIQUE FK → `app_user`, ON DELETE CASCADE) + `job_posting.owner_id`, `contact.owner_id`, `category.owner_id`, `calendar_event.owner_id` (NOT NULL, FK, indeksli). Alt kayıtlar (application, interaction, analysis, …) üst kayıt üzerinden sahiplenir; mevcut "gereksiz çift yönlü FK yok" kuralı korunur.
3. **JWT:** mevcut `JwtService` yeniden kullanılır; subject = `user.id`, ek claim yok. `JwtAuthenticationFilter` `SecurityContext`'e `AuthenticatedUser(id, email)` koyar. `UserDetailsService` DB'den (e-posta ile) okur.
4. **Servis/repository seviyesinde zorunlu kapsam:** `CurrentUser` bileşeni (güvenlik bağlamından id). Her repository sorgusu `owner`/`userProfile` parametresi alır; "ID ile getir" yalnızca `findByIdAndOwnerId(...)`; yetkisiz erişim **404** (varlık sızdırılmaz). `findAll()`/filtresiz sorgular kaldırılır; bunu mimari test (ArchUnit benzeri reflection testi: kapsamsız repository metodu yok) ile güvence altına alırız.
5. **AI önbelleği ve snapshot:** `cache_key` hesabına `userId` eklenir (eşsizlik indeksleri bu sayede kullanıcıya özel olur — mevcut `cache_key` değerleri **yeniden hesaplanmaz**, eski satırlar geçerli kalır; yalnızca yeni anahtarlar `userId|…` ile üretilir, eski önbellek isabeti kaybı kabul edilebilir: 0 başarılı parse, 1 roadmap). `ProfileSnapshotBuilder` giriş yapan kullanıcının profilini alır.
6. **Dosyalar:** erişim yalnızca sahiplik kontrollü endpoint'ten (şimdiki gibi); depolama yolu/UUID değişmez → dosya taşıma gerekmez.
7. **Kayıt (Sign Up) uç noktası:** `POST /api/auth/register` (ad, soyad, e-posta, parola ≥ 8 karakter, hash'lenir; e-posta tekrarı 409), `POST /api/auth/login` e-posta ile, yanıtta kullanıcı özeti. Giriş denemelerinde kaba kuvvet için basit IP+e-posta bazlı oran sınırı (mevcut `RateLimiter` deseni). Mevcut `APP_AUTH_*` değişkenleri yalnızca **bir kez** legacy hesabı oluşturmak için okunur.
8. **Frontend:** Sign In / Sign Up sayfaları (Sage & Sand), parola göster/gizle, anlaşılır doğrulama, Logout; "admin" ifadesi arayüzden kalkar; `AuthContext` kullanıcı adını taşır (Dashboard selamlaması).

## 3. Mevcut verinin korunması — migration planı (V9, tek transaction)

> Önkoşul: `pg_dump` yedeği + tablo başına **içerik hash** karşılaştırması (Sprint 5'te `backups/content-check.sh` ile kurulan yöntem; yalnızca satır sayısı değil).

1. `CREATE TABLE app_user …`
2. **Legacy hesap:** Migration SQL tek başına parola bilmez. İki seçenek (ONAY GEREKİR, bkz. §5-A):
   - **(A, önerilen)** Flyway Java migration/ya da uygulama açılışında bir kez çalışan `LegacyUserBootstrap`: `app_user`'ı **mevcut `APP_AUTH_USERNAME` (e-posta değilse kullanıcının vereceği e-posta) + mevcut `APP_AUTH_PASSWORD_HASH`** ile oluşturur → kullanıcı mevcut şifresiyle girmeye devam eder; hash yeniden üretilmez.
   - (B) Migration SQL'de `legacy@…` yer tutucu kullanıcı + ilk girişte parola belirleme (daha fazla UI/akış, önerilmez).
3. `ALTER TABLE user_profile ADD COLUMN user_id BIGINT`; mevcut tek profil satırı legacy kullanıcıya bağlanır; sonra `NOT NULL` + UNIQUE + FK.
4. `job_posting/contact/category/calendar_event.owner_id` eklenir → **hepsi legacy kullanıcıya backfill** (`UPDATE … SET owner_id = :legacyId`) → `NOT NULL` + FK + indeks. Satır silinmez/yeniden oluşturulmaz; id'ler değişmez (tüm FK'ler olduğu gibi kalır).
5. Unique kısıtlar kullanıcıya göre genişletilir: `category(name)` → `(owner_id, lower(name))`; `skill`'in `(user_profile_id, name)` kısıtı zaten kullanıcıya özel.
6. Doğrulama: migration sonrası `content-check.sh` ile eski sütunlar için hash eşitliği; her kök tabloda `owner_id IS NULL` sayısı = 0; legacy hesapla login + `/api/profile`, `/api/jobs`, `/api/skills`, `/api/contacts` gerçek HTTP kontrolü.
7. **Geri dönüş:** yedekten `psql` ile; V9 yalnızca ekleme + backfill yapar (veri silmez) — başarısızlıkta transaction geri alınır.

## 4. Test planı

- İki kullanıcı fixture'ı: A'nın verisine B ile **her** GET/PUT/DELETE uç noktasında erişim → 404 (parametrik test, tüm controller'lar); liste uçlarında B'ye A'nın kayıtları dönmez; Dashboard/Insights/Calendar sayıları izole; AI cache anahtarı kullanıcıya özel (aynı CV metni → iki ayrı önbellek satırı); fotoğraf/CV dosyası başka kullanıcıya 404; JWT'siz 401; e-posta tekrarı 409; zayıf parola 400; parola hash'i yanıtlarda/log'da yok.
- `@NonTransactionalIntegrationTest` ile (CLAUDE.md): gerçek istek-başına transaction altında.
- Legacy bootstrap testi: boş DB'de, dolu DB'de (idempotent), `APP_AUTH_*` yokken.

## 5. Onayınızı beklediğim kararlar

- **A.** Legacy hesap yaklaşımı (önerilen: mevcut kimlik bilgisi/hash'in tek seferlik devri). Hesabın **e-posta adresi** ne olsun? (Kullanıcı adınız e-posta değilse bir adres vermeniz gerekir.)
- **B.** Yetkisiz erişimde 404 (önerilen) mı 403 mü?
- **C.** `cache_key`'e `userId` eklenmesi ve mevcut önbellek satırlarının olduğu gibi bırakılması.
- **D.** Parola politikası: ≥ 8 karakter, en az bir harf ve bir rakam (öneri).
- **E.** CLAUDE.md "Auth: tek kullanıcılı … Registration kapsam dışı" maddesinin güncellenmesi ve ADR-0003'ün "yerine geçildi" işaretlenmesi.

**Onaylanmadıkça:** kod, V9 migration'ı veya kimlik doğrulama davranışı değiştirilmez.
