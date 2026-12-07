# Karşılaşılan Zorluklar ve Çözümler

Bu dosya, Sprint 1 sırasında karşılaşılan **gerçek** teknik sorunları ve çözüm yöntemlerini kaydeder (ödev teslimi için).

## 1. Spring Boot 3.x artık üretilemiyor
**Sorun:** `start.spring.io` üzerinden proje iskeleti üretirken Spring Boot 3.4.1 istendi, API `400 Bad Request — "Spring Boot compatibility range is >=4.0.0"` döndü.
**Çözüm:** Spring Boot 4.0.10.RELEASE (en eski stabil 4.x, en olgun seçenek) kullanıldı. Detaylar için `docs/decisions/0001-jdk-and-spring-boot-version.md`.

## 2. Spring Security 7 API değişikliği: `DaoAuthenticationProvider`
**Sorun:** `new DaoAuthenticationProvider()` (no-arg) + `setUserDetailsService(...)` derleme hatası verdi: `"constructor DaoAuthenticationProvider cannot be applied to given types"`.
**Çözüm:** Spring Security 7'de constructor artık `UserDetailsService` parametresi zorunlu kılıyor: `new DaoAuthenticationProvider(userDetailsService)`, ardından `setPasswordEncoder(...)`.

## 3. `AutoConfigureMockMvc` paket yolu değişti
**Sorun:** `org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc` Boot 4'te bulunamadı.
**Çözüm:** Yeni paket yolu: `org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc` (jar içeriği incelenerek bulundu: `unzip -l spring-boot-webmvc-test-4.0.10.jar | grep -i mockmvc`).

## 4. Docker ağ adres havuzu tükenmiş
**Sorun:** `docker compose up` ilk denemede `"failed to create network ... all predefined address pools have been fully subnetted"` hatası verdi. Sebep: bu makinede kullanıcının başka projelerine ait **62 adet** Docker ağı zaten mevcuttu.
**Çözüm:** Diğer projelerin ağlarına dokunulmadı (prune yapılmadı). Bunun yerine `docker-compose.yml`'de özel bir subnet (`10.89.42.0/24`) tanımlanarak Docker'ın otomatik havuz ayırma mekanizması baypas edildi. Detaylar: `docs/decisions/0002-postgres-port-and-docker-network.md`.

## 5. Port 5432 çakışması
**Sorun:** Yerel makinede zaten çalışan bir Postgres.app kurulumu 5432 portunu kullanıyordu.
**Çözüm:** Docker Compose'daki PostgreSQL container'ı host tarafında **5433** portuna map edildi (`5433:5432`), container içi port değişmedi.

## 6. BCrypt hash'inin elle kopyalanması sırasında oluşan transkripsiyon hatası
**Sorun:** `tools` profili ile üretilen BCrypt özeti log çıktısından okunup elle `.env` dosyasına yazıldığında (sed komutu üzerinden), giriş denemesi `401 Unauthorized` ile başarısız oldu — özet, şifreyle eşleşmiyordu.
**Teşhis:** Çalışan backend sürecinin gerçek ortam değişkeni (`ps eww`) ve bağımsız bir `python3 bcrypt.checkpw` testi ile doğrulandı: env değişkeni doğru taşınmıştı, ancak hash'in kendisi (muhtemelen elle kopyalama sırasında) yanlıştı.
**Çözüm:** Hash, ayrı bir Java sınıfı (`BCryptPasswordEncoder.encode()` + `matches()` ile kendi kendini doğrulayan bir test) üretilip **doğrudan bir Python betiği aracılığıyla `.env` dosyasına yazıldı** — insan tarafından elle kopyalama adımı tamamen kaldırıldı. Bu, gelecekte sır/özel değerlerin elle değil programatik olarak taşınması gerektiğinin bir hatırlatıcısıdır.
**Ayrıca dikkat:** BCrypt özetleri `$` karakteri içerir; `.env` dosyasında **tek tırnak içinde** saklanmalıdır (`APP_AUTH_PASSWORD_HASH='$2a$10$...'`), yoksa `source .env` sırasında shell bu karakterleri değişken olarak yorumlayıp özeti bozar. Bu durum erken fark edilip `.env.example`'a not düşüldü.

## 7. `GlobalExceptionHandler` 404'leri 500'e çeviriyordu
**Sorun:** Eşlenmemiş bir URL'e (ör. henüz yazılmamış `/api/profile`) geçerli bir JWT ile istek atıldığında, beklenen `404 Not Found` yerine `500 Internal Server Error` dönüyordu.
**Teşhis:** `@ExceptionHandler(Exception.class)` catch-all'ı, Spring MVC'nin eşlenmemiş rotalar için fırlattığı `NoResourceFoundException`'ı da yakalayıp genel 500 yanıtına çeviriyordu.
**Çözüm:** `NoResourceFoundException` için ayrı, daha spesifik bir `@ExceptionHandler` eklendi (genel handler'dan önce değerlendirilir), doğru `404` yanıtını döner.

## 8. TypeScript 7: `baseUrl` kaldırıldı
**Sorun:** `tsconfig.app.json`'da `"baseUrl": "."` kullanıldığında `TS5102: Option 'baseUrl' has been removed` hatası.
**Çözüm:** `baseUrl` satırı silindi; `"paths": { "@/*": ["./src/*"] }` tek başına (modern TS sürümlerinde tsconfig dosyasının bulunduğu dizine göre) doğru çözümleniyor.

## 9. `erasableSyntaxOnly`: constructor parameter properties yasak
**Sorun:** `class ApiError extends Error { constructor(public status: number, message: string) {...} }` derlemede `TS1294: This syntax is not allowed when 'erasableSyntaxOnly' is enabled` hatası verdi.
**Çözüm:** Parametre kısayolu kaldırıldı, alan `class` gövdesinde ayrı tanımlanıp constructor içinde elle atandı.

## 10. Vitest + `defineConfig` tip hatası
**Sorun:** `vite.config.ts`'e `test: {...}` bloğu eklendiğinde `vite`'ın kendi `defineConfig`'i bunu tanımıyordu: `Object literal may only specify known properties, and 'test' does not exist`.
**Çözüm:** `defineConfig` içe aktarımı `'vite'` yerine `'vitest/config'`den yapıldı (Vitest'in sunduğu, Vite + test alanını birleştiren tip).

## 11. Testler arası route sızıntısı (`BrowserRouter`)
**Sorun:** İkinci bir testte `localStorage`'a sahte bir token konup `<App />` tekrar render edildiğinde, beklenen Dashboard yerine hâlâ Login sayfası görünüyordu.
**Teşhis:** `BrowserRouter` gerçek `window.history`'yi kullanır; ilk testte `/login`'e yönlenilmiş URL durumu, ikinci testin render'ına da taşınıyordu.
**Çözüm:** Her testten önce `window.history.pushState({}, '', '/')` ile URL sıfırlandı.

## 12. Docker Compose dosyasındaki önceki docker-network dosyasının scratch workspace'e göre bulunması
**Sorun:** `preview_start` ile frontend dev sunucusu başlatılırken `.claude/launch.json` proje klasöründe arandığı halde bulunamadı; hata mesajı farklı bir dizin (oturumun "scratch workspace"i) gösterdi.
**Çözüm:** `launch.json` hem proje köküne (gelecekteki, proje kökünden başlayan oturumlar için) hem de bu oturumun scratch workspace'ine (şu an için) yazıldı; ikincisinde `--prefix` ile frontend'in mutlak yolu verildi.
