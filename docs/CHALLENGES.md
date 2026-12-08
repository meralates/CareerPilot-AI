# Karşılaşılan Zorluklar ve Çözümler

Bu dosya, Sprint 1 ve Sprint 2 sırasında karşılaşılan **gerçek** teknik sorunları ve çözüm yöntemlerini kaydeder (ödev teslimi için).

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

---

## Sprint 2

## 13. `@Transactional(readOnly = true)` + lazy profil oluşturma → "cannot execute INSERT in a read-only transaction"
**Sorun:** Tek-kullanıcılı profil deseni gereği `ProfileService.getOrCreateProfile()` profil satırı yoksa onu lazy olarak INSERT eder. `profile` paketindeki (Education/WorkExperience/Certificate/Skill/Project/Resume)Service sınıflarının `list()`/`get()` metodları ilk yazıldığında `@Transactional(readOnly = true)` idi ve bu metodu çağırıyordu. İlk gerçek kullanıcı (manuel JWT ile `curl`) testinde `org.postgresql.util.PSQLException: cannot execute INSERT in a read-only transaction` ile patladı.
**Teşhis:** Spring'in `@Transactional` propagation'ı varsayılan olarak `REQUIRED`'dır — iç metod çağrısı (aynı bean içinde veya başka bir enjekte edilmiş servis üzerinden) zaten başlamış olan **fiziksel** transaction'a/connection'a katılır. Dıştaki metod `readOnly = true` ile başladıysa, içeride `readOnly = false` olan bir metod çağrılsa bile JDBC bağlantısı hâlâ salt-okunur modda kalır.
**Önemli not:** Bu hata, **31 otomatik testin hiçbirinde ortaya çıkmadı** — çünkü `@IntegrationTest` meta-annotation'ının kendi sınıf seviyesi `@Transactional`'ı (readOnly olmayan) her zaman yazılabilir bir transaction sağlıyordu, çağrılan metodun kendi annotation'ından bağımsız olarak. Sorun yalnızca **gerçek Docker stack üzerinde canlı `curl` ile manuel E2E testi** sırasında yakalandı — bu da otomatik test paketinin yanı sıra gerçek kullanıcı akışlarının manuel doğrulanmasının neden önemli olduğunu gösteriyor.
**Çözüm:** `profile` paketindeki tüm etkilenen servis metodlarından `readOnly = true` kaldırıldı (`sed` ile toplu değiştirme) — `@Transactional` olarak bırakıldı. 31 test tekrar çalıştırıldı (hâlâ geçiyor) + Docker backend yeniden build edilip `curl` ile 200 OK doğrulandı.

## 14. JPQL'de null parametre + `LOWER()/CONCAT()` → `function lower(bytea) does not exist`
**Sorun:** `JobPostingRepository.search()` ve `ContactRepository.search()`'teki "opsiyonel filtre" deseni — `WHERE (:search IS NULL OR LOWER(x.company) LIKE LOWER(CONCAT('%',:search,'%')))` — arama kutusu boş bırakılıp (yani `:search` Java `null` olarak gönderilip) listeleme ekranı ilk açıldığında `500 Internal Server Error` ile patladı. Bu, Sprint 2D'nin canlı E2E testi sırasında (Job Management ve Network Hub sayfalarının **varsayılan, filtresiz** ilk yüklemesinde) yakalandı — otomatik testler hep belirli bir arama terimiyle çağrıldığı için bu senaryoyu kapsamıyordu.
**Teşhis:** Docker backend logları incelendi: `org.hibernate.exception.SQLGrammarException: ... function lower(bytea) does not exist`. Kök neden: `:search` null gönderildiğinde PostgreSQL JDBC sürücüsü, `LOWER(CONCAT('%', ?, '%'))` ifadesindeki `?` parametresinin tipini çıkaramıyor ve varsayılan olarak `bytea`'ya düşüyor — `lower(bytea)` diye bir fonksiyon olmadığı için sorgu patlıyor.
**Çözüm:** İki repository'deki ilgili JPQL'lerde `:search` parametresi `CAST(:search AS string)` ile açıkça tipli hale getirildi — null olsa bile JDBC artık doğru tipi (varchar) bildiriyor. Düzeltme sonrası hem canlı Docker testi hem 31 backend testi (regresyon kontrolü) geçti.
**Ders:** JPQL'de "`:param IS NULL OR LOWER(...) LIKE ...`" kalıbı kullanılan her yerde parametre `CAST(... AS string)` ile tiplendirilmeli — aksi halde yalnızca "arama terimi boşken" tetiklenen, otomatik testlerde kolayca gözden kaçan bir regresyon riski var. Gelecekte eklenecek benzer arama sorgularında bu kalıp varsayılan olarak uygulanmalı.
**Regresyon testi eklendi:** `JobModuleTest.searchWithoutAnyQueryParametersDoesNotFail`, `NetworkModuleTest.contactListWithoutAnyQueryParametersDoesNotFail`.

## 15. Docker named volume kök sahipliği → gerçek PDF yükleme `"Could not save the uploaded file"` ile başarısız oluyordu
**Sorun:** Sprint 2 kapanışında, otomatik testlerin ötesinde **gerçek bir PDF dosyasıyla** (LibreOffice ile üretilmiş, sentetik olmayan bir `.pdf`) canlı Docker backend'ine karşı ilk kez uçtan uca yükleme denendiğinde `400 Invalid File — "Could not save the uploaded file"` alındı. Daha önce bu yol yalnızca (a) otomatik testlerde (PDFBox ile bellek içi üretilen PDF'ler, gerçek dosya sistemi izinlerine hiç dokunmaz) ve (b) manuel metin girişi akışında (hiç dosya yazmaz) dolaylı olarak doğrulanmıştı — gerçek dosya yazma yolu hiç canlı test edilmemişti.
**Teşhis:** `ResumeStorageService.store()`'daki `catch (IOException ex)` bloğu istisnayı **loglamadan** yutuyordu, bu yüzden önce loglama eklendi; ardından konteyner içinde `ls -la /data/resumes` ile dizinin `root:root` sahipliğinde (mod `755`) olduğu, ama uygulamanın `Dockerfile`'da tanımlı **root olmayan** `careerpilot` kullanıcısıyla çalıştığı görüldü — `touch` denemesi `Permission denied` ile doğrulandı. Kök neden: `docker-compose.yml`'deki adlandırılmış volume (`careerpilot_resume_storage:/data/resumes`) ilk bağlandığında, bind edilen dizin Docker tarafından `root` sahipliğinde oluşturuluyor; imaj içinde bu yolu önceden oluşturup sahipliğini ayarlayan bir adım olmadığı için `careerpilot` kullanıcısı asla yazamıyordu.
**Çözüm:** (1) Zaten var olan (ve artık bozuk durumdaki) canlı volume, `docker compose exec --user root backend chown -R careerpilot:careerpilot /data/resumes` ile hemen düzeltildi. (2) `backend/Dockerfile`'a kalıcı bir düzeltme eklendi — `useradd` adımıyla aynı `RUN` içinde `mkdir -p /data/resumes && chown -R careerpilot:careerpilot /data` yapılarak, imaj içinde dizin **kullanıcı oluşturulmadan önce ve doğru sahiplikle** önceden var ediliyor (Docker'ın "volume ilk kez bağlanırken imajdaki mevcut içerik ve izinleri volume'a kopyalar" davranışından yararlanılarak, gelecekteki taze/temiz volume'lar için de kalıcı olarak çözülmüş olur). (3) `ResumeStorageService.store()`'daki sessiz `catch` bloğuna `log.error(...)` eklendi — bu sınıftaki benzer bir sorun bir daha asla sessizce yutulmayacak.
**Doğrulama:** Düzeltme sonrası gerçek (LibreOffice ile üretilmiş) bir Master CV ve ayrı bir Application CV PDF'i başarıyla yüklendi, PDFBox metin çıkarımı doğru çalıştı, kimlik doğrulamasız indirme `401`, kimlik doğrulamalı indirme orijinal dosyayla **byte-byte özdeş** `200` döndü, ve tam bir `docker compose restart` sonrasında da dosyalar değişmeden okunabildi.
**Ders:** Bir Docker named volume'un ilk mount'ta hangi kullanıcıya ait olacağı, imajın o yoldaki (varsa) önceden var olan içeriğine bağlıdır — root olmayan bir kullanıcıyla çalışan bir imajda yazılabilir bir volume hedefleniyorsa, hedef dizin `USER` direktifinden **önce** oluşturulup o kullanıcıya `chown` edilmelidir; aksi halde yalnızca gerçek bir dosya yazma denemesiyle (otomatik testler veya mock'larla değil) ortaya çıkan, sessizce yutulabilen bir izin hatası riski vardır.

## 16. `ApplicationService.update()` durumu sessizce değiştirip geçmişe event eklemiyordu
**Sorun:** Sprint 2 kapanışında "Edit Application" özelliği (mevcut bir başvurunun CV/referans/kaynak/not/tarih alanlarını sonradan düzenleme) eklenirken, `ApplicationService.update()`'in zaten var olan `applyCommonFields()` yardımcı metodunun `application.setStatus(request.status())` satırını da çalıştırdığı fark edildi — bu satır `create()` ile ortak kullanılıyordu. Sonuç: genel bir düzenleme isteği (`PUT /api/applications/{id}`), ilgili hiçbir `StatusEvent` eklemeden `status` alanını sessizce değiştirebiliyordu. Bu, kullanıcının "durum geçmişi korunsun" talebiyle doğrudan çelişen, **kanıtsız durum değişikliği** riskiydi — `firstResponseAt`/`interviewDates` gibi türetilen alanlarla gösterilen `status` rozeti arasında tutarsızlık oluşabilirdi.
**Teşhis:** Kod incelemesiyle (test başarısızlığıyla değil) bulundu — mevcut 31 testin hiçbiri `update()`'i farklı bir `status` değeriyle çağırmıyordu, bu yüzden sessizce geçiyordu.
**Çözüm:** `applyCommonFields()` → `applyEditableFields()` olarak yeniden adlandırıldı ve `status` ataması oradan çıkarıldı. `create()` artık `applyEditableFields()` çağrısından sonra ayrıca `application.setStatus(request.status())` yapıp ilk `StatusEvent`'i kaydediyor; `update()` durumu **hiç dokunmadan** bırakıyor. Durum değişikliği artık yalnızca `PATCH /api/applications/{id}/status` (`changeStatus()`) üzerinden, her zaman tarihli bir `StatusEvent` ile birlikte mümkün. Frontend'de `ApplicationFormDialog` düzenleme modunda Status alanını hiç göstermiyor ve kullanıcıya "Status is changed from the application list, not here" notunu veriyor.
**Doğrulama:** Gerçek bir başvuru üzerinde tarayıcıda canlı test edildi — CV/referans/not/tarih düzenlendi, kaydedildi, durum rozetinin ve `STATUS HISTORY` listesinin (tek "Application created" event'i) **değişmediği** doğrulandı.
