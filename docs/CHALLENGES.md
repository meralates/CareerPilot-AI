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

---

## Sprint 3A

## 17. `source ../.env && ./mvnw test` ortam değişkenlerini Maven alt sürecine taşımıyordu
**Sorun:** Sprint 3A testlerini ilk çalıştırmada (`cd backend && source ../.env && JAVA_HOME=... ./mvnw test`, PROJECT_STATUS.md'de belgelenen komutun ta kendisi), **52 testin tamamı** `ApplicationContext failure threshold (1) exceeded` ile patladı — kod tabanında hiçbir değişiklik olmadan bile aynı şey olurdu, bu yüzden ilk bakışta yeni `ai`/`profile` kodunun bağlamı bozduğu düşünüldü.
**Teşhis:** Tek bir test sınıfını (`CareerPilotBackendApplicationTests`) tam çıktıyla (tail kullanmadan) tekrar çalıştırınca gerçek kök neden görüldü: `Caused by: java.lang.IllegalStateException: app.security.jwt-secret must be at least 32 bytes long (APP_JWT_SECRET environment variable)`. `.env` dosyasındaki satırlar `export` anahtar sözcüğü **içermiyor** (`DB_NAME=...` biçiminde) — bash'te `source` bunları yalnızca kabuk değişkeni yapar, `export` edilmedikleri için `./mvnw` gibi bir alt süreç bunları hiç göremez.
**Çözüm:** `source ../.env` yerine `set -a && source ../.env && set +a` kullanılır — `set -a` (`allexport`), source edilen dosyadaki her atamayı otomatik olarak dışa aktarır. Bu projede ortam değişkeni gerektiren her komut (testler, yerel `./mvnw spring-boot:run`) için bu kalıp kullanılmalı; düz `source ../.env` sessizce yetersiz kalır ve hata mesajı (çoğu testte context yükleme hatası olarak kademeli yayılır) gerçek nedeni gizler.
**Ders:** Bu tür kademeli/toplu test hatalarında ilk şüphe "yeni kod bağlamı bozdu" olsa da, önce **tek bir test sınıfını tam çıktıyla** (tail/grep ile kırpmadan) çalıştırıp gerçek `Caused by` zincirinin sonuna bakmak gerekir — bu örnekte sorun uygulama kodunda değil, kabuk ortamındaydı.

## 18. `HttpClientErrorException.getHeaders()` artık yok
**Sorun:** `OpenRouterClientImpl`'de 429 yanıtının `Retry-After` header'ını okumak için `ex.getHeaders()` çağrıldığında derleme hatası: `cannot find symbol: method getHeaders()`.
**Çözüm:** Bu sürümde doğru metod adı `getResponseHeaders()` (`RestClientResponseException`'dan gelir) — ayrıca `null` dönebileceği için çağrı `null` kontrolüyle sarıldı.

---

## Sprint 3A kapanış geçişi (gerçek OpenRouter API ile canlı doğrulama)

## 19. `force=true` ile yeniden ayrıştırma, AI çağrısı başarıyla tamamlandıktan SONRA `500` ile patlıyordu
**Sorun:** Kullanıcının gerçek `OPENROUTER_API_KEY`/`OPENROUTER_MODEL` değerlerini `.env`'e eklemesinin ardından yapılan ilk canlı doğrulamada: aynı CV için önce normal bir `parse` (önbelleğe yazan, başarılı) sonra `force=true` ile ikinci bir `parse` çağrısı yapıldığında, AI başarıyla yanıt verip **gerçek token harcadıktan sonra** backend `500 Internal Server Error` döndürdü.
**Teşhis:** Konteyner logları incelendi: `org.postgresql.util.PSQLException: ERROR: duplicate key value violates unique constraint "uq_resume_parse_result_cache_key"`. Kök neden: `CvParsingService.parse()`, aynı `cache_key`'e sahip eski `SUCCESS` satırını `parseResultRepository.delete(existing)` ile silip hemen ardından yeni bir satırı `save()` ile ekliyordu — ikisi de aynı transaction içinde. Hibernate'in varsayılan flush eylem sırası (insert'ler → update'ler → delete'ler) silme işleminden ÖNCE ekleme işlemini veritabanına gönderiyor; bu an için aynı `cache_key`'e sahip iki satır aynı anda var oluyor ve kısmi unique index'i ihlal ediyor. Bu senaryo, mevcut `CvParsingModuleTest`'in cache testi yalnızca `force=true` OLMADAN ikinci bir çağrıyı test ettiği için (ki bu durumda hiç AI çağrısı/satır oluşturma yapılmıyordu) otomatik testlerde hiç yakalanmamıştı — yalnızca gerçek bir `force=true` denemesiyle ortaya çıktı.
**Önemli not:** Bu hata **gerçek, ücretli bir API çağrısının sonucunun kaybolmasına** yol açtı (OpenRouter'a istek gitti, token harcandı, yanıt üretildi, ama transaction rollback olduğu için hiçbir yere kaydedilmedi). Kullanıcının belirlediği "en fazla 3 ücretli istek" bütçesinden birini bu şekilde kaybettik; düzeltme sonrası son kalan istekle yeniden doğrulandı.
**Çözüm:** `parse()`, eski satırı silip yenisini eklemek yerine **aynı satırı yerinde günceller** (`findByCacheKeyAndStatus(...).orElseGet(ResumeParseResult::new)` ile bul-veya-oluştur, ardından alanları `set` edip tek bir `save()` çağır). Bu hem delete/insert sıralama sorununu ortadan kaldırıyor hem de daha basit bir kod yolu. Mocklu bir regresyon testi eklendi (`CvParsingModuleTest.forceReparseAfterSuccessfulCacheUpdatesTheSameRowInsteadOfConflicting`), ardından düzeltme gerçek API ile (bütçedeki son çağrı kullanılarak) tekrar doğrulandı — `200 SUCCESS`, aynı satır (`id=3`) güncellendi, çakışma yok.
**Ders:** Bir entity'yi "sil + yeniden oluştur" ile "güncelle" arasında seçim yaparken, aynı transaction içinde bir unique constraint her iki satırın da geçici olarak bir arada var olabileceği bir ara duruma izin vermiyorsa, **güncelleme** her zaman daha güvenlidir — Hibernate'in flush sırası delete'in insert'ten önce garanti edilmiş şekilde uygulanacağını varsaymaz.

## 20. `docker-compose.yml`, Sprint 3A'da eklenen 5 yeni `OPENROUTER_*` değişkenini backend konteynerine hiç aktarmıyordu
**Sorun:** Kapanış geçişinde ".env Docker'a doğru aktarılıyor mu" kontrolü yapılırken, `docker-compose.yml`'in backend servisinin yalnızca `OPENROUTER_API_KEY`/`MODEL`/`BASE_URL`'i wire ettiği, Sprint 3A'da `application.yml`/`.env.example`'a eklenen `OPENROUTER_TIMEOUT_SECONDS`/`MAX_RETRIES`/`MAX_INPUT_TOKENS`/`MAX_OUTPUT_TOKENS`/`RATE_LIMIT_PER_MINUTE`'un hiç aktarılmadığı görüldü.
**Çözüm:** Eksik 5 satır, `application.yml`'deki varsayılanlarla tutarlı fallback değerleriyle `docker-compose.yml`'e eklendi. Pratik etkisi sınırlıydı (varsayılanlar zaten makuldü), ama `.env`'de özel bir değer verilse bile Docker'da sessizce yok sayılıyor olması gerçek bir yapılandırma tutarsızlığıydı.

---

## Sprint 3B

## 21. `@WithAnonymousUser` metod seviyesinde, sınıf seviyesindeki `@WithMockUser`'ı `@BeforeEach` için de geçersiz kılıyor
**Sorun:** `JobAnalysisModuleTest`'teki yetkisiz erişim senaryosu (`unauthenticatedRequestsAreRejected`, metod üzerinde `@WithAnonymousUser`) ilk çalıştırmada `NullPointerException` ile patladı — `@BeforeEach`'teki `POST /api/jobs` çağrısının yanıt gövdesinden `id` okunamadı.
**Teşhis:** Sınıf seviyesindeki `@WithMockUser(roles = "USER")` normalde `@BeforeEach` dahil tüm test çalıştırmasına uygulanır, ama bir test metodunun kendi `@WithAnonymousUser` override'ı o metodun **tüm** çalıştırması için (kendi `@BeforeEach` çağrısı dahil) güvenlik bağlamını anonim kullanıcıya çeviriyor. Sonuç: `@BeforeEach`'teki ilan oluşturma isteği de `401` döndü, yanıt gövdesi boştu, `id` alanı okunamadı.
**Çözüm:** `@BeforeEach`'teki kurulum istekleri, sınıf seviyesindeki `@WithMockUser`'a güvenmek yerine `spring-security-test`'in `SecurityMockMvcRequestPostProcessors.user("admin").roles("USER")` ile **açıkça** kimlik doğrulanır — böylece hangi test metodu çalışıyor olursa olsun (anonim override'lı olsa bile) kurulum her zaman başarılı olur.
**Ders:** Bir test sınıfında aynı anda hem "varsayılan olarak kimlik doğrulanmış" hem "bu test için anonim" senaryoları test ediliyorsa, paylaşılan `@BeforeEach` kurulumunun kimlik doğrulamasını metod seviyesindeki override'lardan **bağımsız** hale getirmek gerekir.

## 22. `docker compose build` ~1 saat boyunca sessizce askıda kaldı — Docker Desktop'ın buildkit lease'i bozulmuştu
**Sorun:** Sprint 3B kodunu yansıtacak şekilde `docker compose build backend frontend` çalıştırıldığında komut 300 saniyelik ön plan zaman aşımını aşıp arkaplana geçti; ~1 saat sonra tamamlandığında (exit code 0 görünse de) gerçek çıktı incelendiğinde build'in daha ilk adımda (`resolve image config for docker.io/docker/dockerfile:1`) **başarısız olduğu** ve bu yüzden `careerpilot-ai-backend`/`-frontend` imajlarının hiç güncellenmediği görüldü.
**Teşhis:** Gerçek hata mesajı: `unable to lease content: lease does not exist: not found` — Docker Desktop'ın buildkit builder'ındaki içerik kiralama (content lease) durumu bozulmuştu (muhtemelen bu makinedeki başka, ilgisiz projelerin build/container etkinliğinden kalan bir yan etki — `docker ps -a` ile aynı anda başka projelere ait onlarca konteyner olduğu görüldü). `docker compose up -d` çalıştırıldığında konteynerler "Up" görünüyordu ama `docker inspect`'teki imaj ID'leri ve `.Created` zaman damgaları, çalışan imajların bu session'ın build'inden **önceki** (eski) imajlar olduğunu ortaya çıkardı.
**Çözüm:** `docker buildx prune -f` ile bozuk/eski builder cache'i temizlendi (yalnızca build cache'i, hiçbir named volume veya konteyner verisi silinmedi), ardından `docker compose build backend frontend` ~45 saniyede sorunsuz tamamlandı; `docker inspect`'teki imaj `.Created` zaman damgaları yeni build ile eşleşti, `docker compose up -d --force-recreate` ile konteynerler yeni imajlarla değiştirildi ve Flyway logu `V4` migration'ının uygulandığını doğruladı.
**Ders:** Bir `docker compose build` komutunun "exit code 0 ile tamamlandı" görünmesi, imajın gerçekten güncellendiği anlamına gelmez — özellikle uzun süren/arkaplana geçen build'lerde, ham çıktı (yalnızca `tail` ile kırpılmış değil) incelenmeli ve `docker inspect <image> --format '{{.Created}}'` ile imajın gerçekten yeni olduğu, çalışan konteynerin (`docker inspect <container> --format '{{.Image}}'`) o yeni imaj ID'sini kullandığı teyit edilmelidir.

---

## Sprint 3C kapanış geçişi (gerçek OpenRouter API ile canlı doğrulama)

## 23. `GET /api/resumes/{id}` (yanlışlıkla `DELETE /{id}` ile aynı yola denk gelen bir istek) `404` yerine `500` döndürüyor
**Sorun:** Canlı doğrulama sırasında, Application CV metninin AI tarafından değiştirilmediğini bağımsız bir yoldan teyit etmek için denenen (uygulamanın kendi frontend'inin hiç çağırmadığı) `GET /api/resumes/2` isteği, beklenen `404 Not Found` yerine `500 Internal Server Error` döndürdü. Bu, Sprint 3C'nin CV Optimizer/Interview Preparation özellikleriyle ilgisiz, önceden var olan genel bir `common`/`profile` modülü hatasıdır — yalnızca bu kapanış geçişinde rastlantısal bir hata-ayıklama isteğiyle ortaya çıktı.
**Teşhis:** Konteyner dışı yerel backend log'u incelendi: `org.springframework.web.HttpRequestMethodNotSupportedException: Request method 'GET' is not supported`. Kök neden: `ResumeController`'da `/api/resumes/{id}` yolu yalnızca `@DeleteMapping` ile tanımlı (`GET /api/resumes/{id}` diye bir uç nokta hiç yok) — Spring MVC, path'i eşleştirip HTTP metodunu eşleştiremediğinde `HttpRequestMethodNotSupportedException` fırlatır (doğru davranış `405 Method Not Allowed` olurdu), ama `GlobalExceptionHandler`'da bu istisna için özel bir `@ExceptionHandler` **yok** — son çare `@ExceptionHandler(Exception.class)` onu yakalayıp genel `500`'e çeviriyor (bkz. CHALLENGES.md #7'deki `NoResourceFoundException` düzeltmesiyle aynı sınıf sorun, ama farklı bir istisna türü için).
**Durum:** **Düzeltildi (Sprint 3E)** — `GlobalExceptionHandler`'a `HttpRequestMethodNotSupportedException` için özel bir `@ExceptionHandler` eklendi (405 döner). `GlobalExceptionHandlerTest` ile ve gerçek Docker backend'ine karşı canlı bir HTTP isteğiyle (var olmayan bir kaynak ID'si kullanılarak, veri değiştirilmeden) doğrulandı.
**Ders:** `GlobalExceptionHandler`'ın `Exception.class` genel yakalayıcısı, Spring MVC'nin kendi iyi-bilinen istisnalarını (`NoResourceFoundException`, şimdi de `HttpRequestMethodNotSupportedException`) doğru HTTP durum koduna çevirmek yerine hepsini `500`'e düşürme riski taşıyor — ileride benzer bir Spring MVC istisnasıyla karşılaşılırsa aynı kalıp (özel `@ExceptionHandler` eklemek) uygulanmalı.

---

## Sprint 3D

## 24. Türkçe yerel ayar (locale), `toLowerCase()` ile "SPRING BOOT"u "sprıng boot"a çeviriyordu — FR-06'nın "deterministik normalize et" şartını bizzat ihlal ediyordu
**Sorun:** `TechnologyNormalizer.normalize()` (Bulk Job Analysis'in "aynı teknoloji bir ilanda yalnızca bir kez sayılsın" kuralı için yazıldı) ilk testinde `TechnologyNormalizerTest.caseAndWhitespaceVariantsNormalizeToTheSameKey` başarısız oldu: `"SPRING BOOT".toLowerCase()` beklenen `"spring boot"` yerine `"sprıng boot"` (noktasız "ı") üretti.
**Teşhis:** Bu makinenin/JVM'in varsayılan yerel ayarı Türkçe — Türkçe'de `'I'.toLowerCase()` İngilizce'deki gibi `'i'` değil, noktasız `'ı'`'ya dönüşür ("dotted/dotless i" kuralı). `String.toLowerCase()`'in parametresiz hâli platformun varsayılan yerel ayarını kullanır; bu proje bugüne kadar hiçbir yerde kullanıcı girdisini bir karşılaştırma/gruplama anahtarına çevirmediği için bu sorunla hiç karşılaşılmamıştı.
**Önemli not:** Bu yalnızca bu geliştirme makinesine özgü bir hata değildi — **aynı kod, farklı bir sunucu/konteyner yerel ayarında FARKLI bir normalleştirilmiş anahtar üretirdi** (ör. Türkçe yerel ayarda `"sprıng boot"`, İngilizce'de `"spring boot"`), ki bu tam olarak FR-06'nın "teknoloji isimlerini deterministik olarak normalize et" şartının **tersidir**. Hata, gerçek bir canlı ortama hiç ulaşmadan, ilk birim testi çalıştırmasında yakalandı.
**Çözüm:** `TechnologyNormalizer.normalize()`, `toLowerCase()` yerine kasıtlı olarak `toLowerCase(Locale.ROOT)` kullanacak şekilde düzeltildi — yerel ayardan tamamen bağımsız, her ortamda aynı sonucu üreten bir dönüşüm.
**Ders:** Bir metni "deterministik" bir karşılaştırma/gruplama anahtarına çevirirken `toLowerCase()`/`toUpperCase()`'in parametresiz hâli asla kullanılmamalı — her zaman `Locale.ROOT` (veya başka sabit bir yerel ayar) açıkça belirtilmeli. Gelecekte eklenecek benzer bir normalleştirme/gruplama anahtarında bu kalıp varsayılan olarak uygulanmalı.

---

## Sprint 3D kapanış geçişi (gerçek OpenRouter API ile canlı doğrulama, izole veritabanı)

Bu kapanış geçişinde, canlı/manuel E2E testinin otomatik test paketinin asla yakalayamayacağı üç ayrı, gerçek backend hatası bulundu — üçü de **aynı kök nedenin** (bir okuma isteğinin birden fazla ilan üzerinde döngüyle `JobAnalysisService`'in ilgili metodlarını çağırması) farklı yüzleri.

## 25. `BulkJobAnalysisService.candidates()` `readOnly = true` idi ama içeride yazabilen bir metodu çağırıyordu
**Sorun:** `GET /api/bulk-job-analysis/candidates?seniority=Senior` (en az bir "Senior" ilanın analiz sonucu outdated olduğu bir durumda) `500 Internal Server Error` döndürdü; hata gövdesi `UnexpectedRollbackException: Transaction silently rolled back because it has been marked as rollback-only` idi.
**Teşhis:** `candidates()` `@Transactional(readOnly = true)` idi ama her ilan için `jobAnalysisService.getLatest()`'i çağırıyordu — bu metod, outdated bayrağını tazelerken bir `save()` (yazma) yapabilir. Aynı fiziksel transaction'ı (REQUIRED propagation ile) paylaşan dış `readOnly=true` sarmalayıcı, bu iç yazmayı JDBC seviyesinde engelliyor ve transaction'ı rollback-only işaretliyordu — **tam olarak CHALLENGES.md #13'teki hata sınıfının bir tekrarı**, bu kez yeni (Sprint 3D) kodda.
**Çözüm:** `candidates()`'tan `readOnly = true` kaldırıldı.
**Ders:** Bu hata **109 otomatik testin hiçbirinde ortaya çıkmadı** (`BulkJobAnalysisModuleTest` dahil, dolaylı olarak aynı senaryoyu zaten kapsıyordu) — çünkü `@IntegrationTest`'in kendi sınıf seviyesi `@Transactional`'ı (readOnly olmayan) her zaman fiziksel transaction'ı zaten açmış durumda oluyor; iç metodun kendi `readOnly=true`'su REQUIRED propagation ile bu transaction'a katılırken etkisiz kalıyor. Yani **bu hata sınıfı, mevcut test harness'inin yapısal bir kör noktası** — yalnızca gerçek bir HTTP isteğinin kendi, taze fiziksel transaction'ını açtığı canlı/manuel bir testte ortaya çıkabilir. CHALLENGES.md #13'ün dersi ("otomatik testler + gerçek E2E testi ikisi de gerekli") burada ikinci kez, daha keskin bir şekilde doğrulandı.

## 26. `JobAnalysisService.getLatest()`'in attığı `ResourceNotFoundException`, çağıran tarafından hemen yakalansa bile paylaşılan transaction'ı bozuyordu
**Sorun:** #25 düzeltildikten SONRA bile aynı uç nokta hâlâ `500`/`UnexpectedRollbackException` veriyordu — ama yalnızca seçilen ilanlardan EN AZ BİRİ hiç analiz edilmemişse (ki bu, Bulk Job Analysis'in tam olarak desteklemesi gereken, gayet normal/sık bir senaryodur).
**Teşhis:** `BulkJobAnalysisService`, her ilan için `getLatest()`'i bir `try { } catch (ResourceNotFoundException ex) { }` bloğuyla çağırıyordu — "analiz yok" durumunu normal akışa çevirmek için. Ancak `getLatest()`'in kendisi `@Transactional`'dır; bu istisna KENDİ transaction sınırından (REQUIRED propagation, aynı fiziksel transaction) geçerken, Spring'in transaction interceptor'ı ambient transaction'ı **rollback-only** olarak işaretler — çağıran bunu hemen yakalayıp yutsa bile, işaret zaten konmuştur. Döngüdeki dış `@Transactional` metod (`candidates()`/`analyze()`) sonunda commit etmeye çalıştığında `UnexpectedRollbackException` fırlar. Yani: istisna tabanlı akış kontrolü (bir servis metodunun normal/beklenen bir durumu sinyallemek için istisna fırlatması) Spring'in transaction yönetimiyle temelde uyumsuzdur — "yakalandı" olması transaction'ı kurtarmaz.
**Çözüm:** `JobAnalysisService`'e, istisna fırlatmak yerine `Optional<JobAnalysisResponse>` dönen yeni bir `findLatestIfExists()` metodu eklendi (outdated tazeleme dahil, `getLatest()` ile birebir aynı mantık); `getLatest()` artık bu metodu çağırıp boşsa istisna fırlatıyor (tekil-ilan uç noktası için dış sözleşme değişmedi). `BulkJobAnalysisService`'teki HER İKİ döngü (`candidates()` ve `analyze()`) `try/catch` yerine bu `Optional` dönüşünü kullanacak şekilde yeniden yazıldı.
**Önemli not:** Bu, #25'ten **daha ciddi** bir hataydı — "ilan hiç analiz edilmemiş" Bulk Job Analysis'in listelemesi gereken EN SIK senaryolardan biridir (bkz. FR-06 "Analiz edilmemiş... ilanların gösterilmesi"); düzeltilmeden bırakılsaydı, özellik seçilen ilanlardan herhangi biri analiz edilmemişse (neredeyse her gerçek kullanımda olacağı gibi) tamamen çalışmaz olurdu.
**Ders:** Bir `@Transactional` metodun attığı bir istisna, çağıran tarafından (aynı fiziksel transaction içinde) yakalansa bile transaction'ı rollback-only işaretlemeye zaten yetmiştir — "normal, beklenen bir durum" (burada: "bu ilan için analiz yok") için ASLA istisna kullanılmamalı; bunun yerine `Optional`/nullable dönüş tercih edilmeli, özellikle de bu metodun birden fazla kez bir döngüde, paylaşılan bir transaction içinde çağrılması bekleniyorsa.

## 27. `ProfileSnapshotBuilder.build()`, `Project.relatedSkills`'in (bir `HashSet`) sırasız yinelemesi yüzünden deterministik DEĞİLDİ — dört AI özelliğinin TAMAMININ önbellek anahtarını etkiliyordu
**Sorun:** Birden fazla yetkinlikle ilişkilendirilmiş TEK bir proje ve HİÇ DEĞİŞMEYEN bir profille, art arda iki `force=true` ilan analizi çağrısı **farklı** `profile_version_hash` değerleri üretti (`a299deec14...` → `2d8475d1a4...`) — hiçbir profil alanı gerçekte değişmediği hâlde.
**Teşhis:** `ProfileSnapshotBuilder.build()`, `project.getRelatedSkills().stream().map(Skill::getName).collect(Collectors.joining(", "))` ile projenin ilişkili yetkinliklerini yazdırıyordu. `relatedSkills` bir `Set<Skill>` (`HashSet`) ve `Skill` entity'si `equals`/`hashCode` override ETMİYOR — bu yüzden her farklı Hibernate oturumunda/sorguda yüklenen Skill nesneleri farklı varsayılan (identity tabanlı) `hashCode()` değerlerine sahip oluyor, bu da `HashSet`'in iç kova (bucket) sırasını ve dolayısıyla yineleme sırasını (ör. "Java, Kubernetes" vs "Kubernetes, Java") ÖNGÖRÜLEMEZ şekilde değiştiriyor. Bu metnin hash'i (`profileVersionHash`) `JobAnalysis`/`Preparation`/`Roadmap`'in **TÜMÜNÜN** önbellek anahtarının bir parçası olduğu için, bu sahte "profil değişti" sinyaline yol açıyor — gereksiz "outdated" işaretlemesi ve gereksiz yeniden analiz (gerçek, ücretli AI çağrıları!) riski demek.
**Önemli not:** Bu hata Sprint 3B'den beri (ProfileSnapshotBuilder'ın ilk yazıldığı sprint) kod tabanında mevcuttu ama hiç fark edilmemişti — yalnızca bu kapanış geçişinde, aynı anda birden fazla ilanı art arda force-reanalysis ile test ederken (gerçek bir kullanım deseni, otomatik testlerde hiç denenmemiş) ortaya çıktı.
**Çözüm:** `ProfileSnapshotBuilder`'daki ilgili satıra `.sorted()` eklendi — yetkinlikler artık her zaman alfabetik sırayla yazdırılıyor, Set'in iç yineleme sırasından tamamen bağımsız. Regresyon testi eklendi: `ProfileSnapshotBuilderTest` (alfabetik OLMAYAN bir ekleme sırasıyla oluşturulan bir projenin çıktısının her zaman alfabetik olduğunu doğrular).
**Ders:** `equals`/`hashCode` override etmeyen bir entity türünün bulunduğu HERHANGİ bir `Set`, yinelendiğinde (özellikle bir hash/önbellek anahtarına katkıda bulunan bir metinde) ASLA ham sırayla kullanılmamalı — `List`'e çevrilip açıkça sıralanmalı (ör. isme göre). Bu, yalnızca bu tek satırla sınırlı olmayan, projenin tüm AI özellik ailesini (dört özelliğin hepsi aynı `ProfileSnapshotBuilder`'ı paylaşıyor) etkileyen, genel bir ders.

### Sprint 3D'ye devreden, o kapanışta düzeltilmemiş küçük bir bulgu — Sprint 3E'de çözüldü
Boş `jobPostingIds` listesiyle `POST /api/bulk-job-analysis` çağrıldığında, bean validation hata mesajı ("jobPostingIds: boş değer olamaz") **Türkçe** döndü — aynı kök neden (JVM'in varsayılan yerel ayarının Türkçe olması), bu kez Spring'in yerleşik `@NotEmpty` mesaj paketini etkiliyor. Arayüz dili İngilizce olması gerektiği için bu bir tutarsızlık, ama gerçek ürün arayüzünden hiç ulaşılamaz (frontend'teki "Analyze" butonu seçim boşken zaten devre dışı) — yalnızca doğrudan API çağrısıyla tetiklenebilir. Kapsam dışına taşınmadan (global `Locale.setDefault(...)` gibi uygulama geneli bir yapılandırma değişikliği bu kapanış kontrolünün kapsamı dışında), Sprint 3E kontrol listesine eklendi, o kapanışta düzeltilmedi.

**Sprint 3E çözümü:** `CareerPilotBackendApplication`'a bir static initializer blok eklendi (`Locale.setDefault(Locale.US)`). `main()` içine koymak yerine static blok kasıtlıdır: bu sınıf hem gerçek çalıştırmada hem de `@SpringBootTest`'in yapılandırma kaynağı olarak (paket üzerinden `@SpringBootConfiguration` araması ile) her zaman yüklendiğinden, JVM varsayılanını hem gerçek çalıştırmada hem testlerde tutarlı biçimde sabitler — yalnızca `main()`'e koysaydı, `@SpringBootTest`'ler (hiçbir zaman `main()`'i çağırmaz) bu düzeltmeden etkilenmezdi. `BulkJobAnalysisModuleTest.validationErrorMessageForEmptyJobPostingIdsIsEnglishNotLocalized` ile ve gerçek Docker backend'ine karşı canlı bir HTTP isteğiyle doğrulandı.

## Sprint 3E (Integration Tests & Stabilization — yeni özellik yok)

### 28. `@IntegrationTest`'in sınıf seviyesindeki `@Transactional`'ı, #25/#26/#27'nin ÜÇÜNÜ de yapısal olarak hiç yakalayamıyordu — 109 otomatik testin hiçbiri bu üç hatayı bulamadı
**Sorun:** Sprint 3D kapanışında bulunan üç hata (#25 readOnly ihlali, #26 rollback-only poisoning, #27 Set sırası determinizmi) için regresyon testi yazılması istendiğinde, mevcut `@IntegrationTest` (sınıf seviyesinde `@Transactional`, otomatik rollback) ile bu testlerin YAZILAMAYACAĞI görüldü — çünkü bu anotasyon, tüm test metodu boyunca TEK bir fiziksel transaction/Hibernate oturumu paylaştırır; bu da gerçek üretim trafiğinde (her HTTP isteği kendi taze transaction'ını/oturumunu açar) hiç oluşmayan bir koşuldur ve tam olarak #25/#26/#27'yi gizleyen koşuldur.
**Çözüm:** `com.careerpilot.NonTransactionalIntegrationTest` adlı yeni bir meta-anotasyon eklendi — `@IntegrationTest` ile birebir aynı (`@SpringBootTest` + `@AutoConfigureMockMvc` + `@ActiveProfiles("test")`) ama **`@Transactional` YOK**. Bu anotasyonu kullanan `TransactionBoundaryRegressionTest` (5 test), her `mockMvc` çağrısının kendi taze transaction'ını/oturumunu açmasına izin vererek üç hatanın da gerçek regresyon testini yazabildi (ör. analiz edilmiş+edilmemiş ilanların birlikte toplu analizi, profil snapshot hash'inin ayrı HTTP istekleri/oturumlar arasında kararlılığı). Rollback olmadığı için her test metodu kendi oluşturduğu veriyi `@AfterEach`'te elle temizliyor (`job_posting`/`user_profile` `deleteAll()` — CASCADE ile tüm bağımlı tabloları temizler).
**Ders:** Bir "entegrasyon testi" harness'inin KENDİ izolasyon mekanizması (burada: otomatik rollback için paylaşılan transaction), test ettiği sistemin gerçek çalışma zamanı davranışıyla (burada: istek başına taze transaction) uyuşmadığında, o mekanizma bazı hata sınıflarını YAPISAL olarak hiç göremez — "109 test de geçti" bu durumda "hata yok" anlamına gelmez. Bu sınıf hatalar için ayrı, bilerek izolasyonu daha az olan bir test varyantı (ya da gerçek, izole bir ortamda manuel/canlı HTTP doğrulaması) gerekir.

## Sprint 4 (Dashboard, Career Calendar, Application Insights)

### 29. `firstResponseAt` kullanıcının KENDİ durum değişikliğini şirket geri dönüşü sayıyordu; `interviewDates` mülakat tarihi değil, "durum kaydedildiği an"dı
**Sorun:** Sprint 2'den kalan `ApplicationResponse`, "ilk geri dönüş"ü `ASSESSMENT/INTERVIEW/OFFER/REJECTED` olan ilk durum kaydının zamanı olarak, `interviewDates`'i ise `INTERVIEW` kayıtlarının `eventAt`'i olarak türetiyordu. `eventAt` her zaman `Instant.now()`'dır; yani kullanıcı kendi başına "REJECTED" işaretlese bile şirket geri dönmüş görünüyordu, ve gelecekteki bir mülakat tarihi **hiçbir yerde saklanamıyordu** (Dashboard "Upcoming Interviews" ve takvim mülakatları bu yüzden mümkün değildi). Response Rate bu haliyle güvenilir hesaplanamazdı.
**Çözüm:** V7 ile `status_event.response_source` (`USER_UPDATE` varsayılan / `COMPANY_RESPONSE` / `AUTO_ACKNOWLEDGEMENT`) ve `status_event.scheduled_at` eklendi. `firstResponseAt` yalnızca `COMPANY_RESPONSE`'tan, `interviewDates` yalnızca `scheduledAt`'ten türetilir. Mevcut kayıtlar `USER_UPDATE` kalır (geçmişe dönük geri dönüş uydurulmaz). İki eski `JobModuleTest` beklentisi bu yeni (doğru) anlama göre bilerek güncellendi. Arayüzde durum değiştirirken "kimden" ve (mülakat için) tarih/saat sorulur.
**Ders:** "Türetilen alan" ilkesi (tek kaynak) yalnızca kaynak veri gerçekten istenen anlamı taşıyorsa doğrudur; istatistik gereksinimi geldiğinde türetmenin girdisini ilk önce sorgulamak gerekir.

### 30. `ON DELETE SET NULL` ile bağlanan takvim etkinliği, `@IntegrationTest`'te 500 verdi — üretim hatası değil, #28'in tekrarı
**Sorun:** İlişkili kişi silindikten sonra manuel etkinliği tekrar listeleyen test `TransientPropertyValueException` ile 500 döndü: tek paylaşılan Hibernate oturumunda `CalendarEvent` hâlâ silinmiş `Contact`'a referans veriyordu (DB'deki `SET NULL` oturuma yansımaz).
**Çözüm:** Üretimde her istek taze oturum açtığı için bu bir kod hatası değildi; senaryo `@NonTransactionalIntegrationTest` ile (`CalendarSourceDeletionRegressionTest`) gerçek istek davranışıyla yeniden yazıldı ve geçti (ilan silinince son tarih satırı gider, kişi silinince takip gider, manuel etkinlik kalır ve bağlantısı boşalır). Aynı test Dashboard/Insights uç noktalarını da taze oturumda çalıştırır.
**Ders:** DB-seviyesi silme davranışları (`CASCADE`/`SET NULL`) yalnızca `@NonTransactionalIntegrationTest` ile doğrulanabilir.

### 31. Küçük bulgu: Dashboard sayfası başlığı yüklenirken görünmüyordu (App.test regresyonu)
Ham `DashboardPage` yükleme durumunda `<h1>` render etmiyordu; mevcut `App.test` ("dashboard shell") bunu yakaladı. Başlık artık yükleme/hata durumlarında da görünen ortak bir `PageShell`'dedir. Ayrıca tam frontend paketinde bir kez `CvOptimizerSection.test`'in `findByText` zaman aşımına uğradığı görüldü; tekrar çalıştırmada geçti (yük altında zamanlama kaynaklı, Sprint 4 koduyla ilgisiz bir kırılganlık). **Kapanışta incelendi ve çözüldü:** CPU yükü simüle edilerek (çekirdek×2 meşgul döngü) 3 çalıştırmanın 2'sinde yeniden üretildi. Kök neden: bileşen Radix Select'i yalnızca bir Application CV seçiliyken bağladığından, jsdom'daki İLK Select bağlaması ~0.6-0.9 sn'lik tek seferlik soğuk-başlangıç maliyetidir; bunu ilk ödeyen test varsayılan 1 sn'lik `findBy` sınırına çok yakındı. Uygulama hatası yok. Düzeltme: test dosyasına bir `beforeAll` ile bu soğuk başlangıç zamanlanmış hiçbir iddianın dışında bir kez ödendi; testler devre dışı bırakılmadı, bireysel timeout'lar artırılmadı. Doğrulama: yük altında 4 ardışık tam paket 49/49 (düzeltmeden önce 3'ten 2'si başarısız).

## Sprint 5 (Product Experience & Core Improvements)

### 32. Beyaz ekran: kök neden analizi (kısmen kanıtlı, tam yeniden üretim yapılamadı)
Gerçek hesapla giriş yapamadığım için (kullanıcı parolası bende yok) kullanıcının makinesindeki beyaz ekran birebir yeniden üretilemedi; bunun yerine koddan doğrulanabilir **iki mekanizma** bulundu ve ikisi de kapatıldı: (1) nginx `try_files … /index.html` eksik `/assets/*.js` isteğine `index.html`'i **200 + text/html** ile dönüyordu (doğrulandı: `curl -I /assets/x.js` → 200 text/html); eski bir service worker/sekme kaldırılmış bir bundle isteyince tarayıcı HTML'i JS sanıp boş sayfa gösterir. (2) Hiç `ErrorBoundary` yoktu: herhangi bir render istisnası (ör. geçersiz tarihte `Intl.DateTimeFormat.format` RangeError) tüm React ağacını söküp boş beyaz ekran bırakıyordu. Ayrıca 401'de token siliniyor ama `isAuthenticated` true kalıyordu. **Çözüm:** nginx `/assets/` için 404, sw/index için `no-cache`; PWA `skipWaiting/clientsClaim/cleanupOutdatedCaches`; kök + rota bazlı `ErrorBoundary` (rota değişince sıfırlanır); güvenli tarih biçimleyiciler; 401 → `AuthProvider` senkronu; `vite:preloadError` tek seferlik reload. **Doğrulama sınırı:** testte bozuk (`{}`) API yanıtlarıyla 2 tur × 8 sayfa art arda geçiş + gerçek tarayıcıda 3 tur × 8 sayfa geçiş kabuğu bozmadı; kullanıcının makinesindeki tam sebep (eski SW cache'i mi, belirli veri şekli mi) kanıtlanamadı — bu dürüstçe açık.

### 33. "Import Skills butonu görünmüyor"
Buton kaynakta (`SkillsTab` → `SkillImportDialog`), Docker bundle'ında ve Career Development sayfasında mevcuttu; Git'te commit'liydi. En olası neden #32'deki eski service worker/precache bundle'ıydı (kullanıcı eski bir JS paketi görüyordu). Aynı düzeltme geçerli. Ayrıca Docker build cache'i bu oturumda `COPY src` katmanını eski bırakmıştı: `docker compose build` yeni değişikliği içermeyen **eski** backend imajı üretti (Flyway "7 migrations" gösterince fark edildi) → `--no-cache` ile yeniden üretildi. Ders: imaj sürümü, kaynaktaki bir özelliğin çalışan imajda **gerçek HTTP yanıtıyla** doğrulanmasıyla teyit edilmeli (bu sprintte `smallSample` bu yolla doğrulandı).

### 34. Resume AI hatası: kök neden adayları ve bulunan gerçek hata
Gerçek CV ile gerçek çağrı yapılmadı (yasak). Koddan: (a) `CvParsingService.parse` `@Transactional` + AI istisnası fırlatınca FAILED satırı **geri alınıyordu** — DB'de `resume_parse_result` 0 satır (doğrulandı), yani hata nedeni hiç saklanmıyordu → `noRollbackFor`, test: `ResumeParseFailurePersistenceTest`; (b) çıktı sınırı 2000 token — gerçek bir CV'nin yapılandırılmış JSON'u buna sığmayabilir, yarım JSON "AI Response Invalid" olurdu → CV parse 4000 token, `finish_reason=length` açık mesaj; (c) 30 sn zaman aşımı uzun çıktılar için kısaydı → 60 sn. **Doğrulanamayan:** kullanıcının gördüğü hatanın bu üçünden hangisi olduğu; hata mesajı artık saklanıyor ve arayüzde anlaşılır gösteriliyor, bir sonraki denemede kesinleşir.

### 35. Test yan etkisi: takılı kalan vitest süreçleri
Zaman aşımına uğrayan komutlar arkada ~60 vitest/jsdom süreci bıraktı ve testleri yavaşlatıp sahte zaman aşımları üretti; süreçler temizlenince 63/63 geçti. Ders: arka plana alınan test koşuları bitmeden yenisi başlatılmamalı.

## #36 — Mevcut testler tek kullanıcı varsayıyordu
`@WithMockUser` ile çalışan testler artık `CurrentUser` ister. Test yapılandırması (`TestCurrentUserConfig`, iki meta-anotasyona import edilir) gerçek JWT varsa o kullanıcıyı, yoksa sabit bir varsayılan test kullanıcısını döndürür; böylece eski testler değişmeden çalışır, izolasyon testleri (`MultiUserIsolationTest`) gerçek kayıt/JWT akışını kullanır. Kayıt/giriş hız sınırı testte yükseltildi (`auth-attempts-per-minute`).

## #37 — plpgsql değişken adı çakışması
V9'daki `full_name` değişkeni `user_profile.full_name` sütunuyla "ambiguous" hatası verdi; değişken `owner_name` yapıldı. Hata test veritabanında yakalandı (Postgres DDL transaction'ı geri aldı), gerçek DB'ye ulaşmadı.

## #38 — Jackson 2/3 uyumsuzluğu dış API sağlayıcısında (Sprint 6)
Boot 4'te `RestClient.body(JsonNode.class)` Jackson 3 türlerini bekler; sınıf `com.fasterxml` (Jackson 2) `JsonNode` kullandığı için canlıda her çağrı 502 verdi. Sağlayıcıyı taklit eden testler bunu yakalayamadı; gerçek konteynerden canlı arama yakaladı. Çözüm: gövde `String` okunup Jackson 2 `ObjectMapper` ile ayrıştırıldı; yerel sahte HTTP sunucusuyla `ArbeitnowProviderTest`. Ders: dış HTTP sağlayıcıları için en az bir gerçek-HTTP testi gerekir.

## #39 — Yeni NOT NULL sütun eski test verisini kırdı (Sprint 6)
`roadmap.title` NOT NULL (V10, geriye dönük doldurulmuş) olduğundan entity'yi doğrudan kaydeden eski bir test hata verdi; üretim kodu başlığı her zaman atar. Test düzeltildi.

## #40 — Jackson 3: eksik primitive alan isteği reddediyor (Sprint 7)
`FAIL_ON_NULL_FOR_PRIMITIVES` açık olduğundan `boolean force` içermeyen istek gövdesi "Malformed" döndü. İstek kaydı `Boolean force` + `forced()` yardımcısına çevrildi.

## #41 — `.formatted()` içinde `%` (Sprint 7)
Metin bloğundaki `300%` `UnknownFormatConversion` verdi; `%%` ile kaçırıldı.

## #42 — HTML'den metin çıkarma artefaktları (Sprint 7)
Satır içi etiketler boşlukla değiştirilince "Java ." gibi kırıklar oluştu; satır içi etiketler boş dizeyle, blok etiketleri (td/th/table/nav…) satır sonuyla değiştirildi. Şirket adı eşleştirmede "A.Ş." → "a s" olarak bölünüyordu; sonek jetonuna normalize edildi.

## #43 — Yerel e2e ortamında `APP_LEGACY_EMAIL` boşluğu (Sprint 7)
İzole veritabanında V9 `APP_LEGACY_EMAIL` boş olduğu için başlamadı; e2e için kurgusal bir değer verildi.

## #44 — Başarısız URL analizinde eski sonuç görünür kalıyor (Sprint 7, ÇÖZÜLDÜ)
Yeni bir URL analizi 422 verdiğinde önceki sonuç panelin altında kalıyordu; yanıltıcıydı. Çözüm: `JobAnalyzer` her analiz başında önceki sonucu temizler (vitest testi).

## #45 — Gerçek model, doğrulayıcıların görmediği biçimde şişirdi (Sprint 7 kapanışı)
Stub'la test edilen doğrulayıcılar sayı/metrik ve kayıt eşleşmesini yakalıyordu; gerçek model ise mesleki özet önerisinde "high-scale", "proven track record", "proficient" gibi CV'de olmayan niteleyiciler ekledi (iki çağrıda da). Aynı çağrıda cinsiyet varsayımı ("she/her") da vardı. Çözüm: prompt kuralları + deterministik `inflatesClaims` koruması + birim testi. Ders: AI kalitesi yalnızca mock ile doğrulanamaz; prompt kuralı tek başına yetmez, çıktı koruması gerekir.

## #46 — DNS rebinding: JDK HttpClient'ta adres sabitlenemiyor (Sprint 7 kapanışı)
`java.net.http.HttpClient` bağlantıda DNS'i yeniden çözdüğü için doğrulama ile bağlantı arasındaki pencere kapatılamıyordu. Çözüm: doğrulanan `InetAddress`'e doğrudan soket açan minimal HTTP/1.1 taşıma (`PinnedHttpTransport`); HTTPS'te SNI + ana makine adı doğrulaması elle yapılandırıldı; gerçek soketli testler.

## #47 — Gerçek kullanıcı testinde doğruluk hataları (Sprint 7 Final Quality, ÇÖZÜLDÜ)
Mecostech/OREDATA analizlerinde: React Native → React web "Met" sayıldı; "Docker, Kubernetes ve/veya OpenShift" gereksinimi iki bağımsız zorunlu madde gibi puanlandı (Kubernetes MISSING puan kırdı); ilanda olmayan Kafka öğrenme önerisi çıktı; REST API gereksinimi kayboldu; CV özeti React web/mikroservis/kıdem iddiası yaptı. Kök neden: eşleştirme tamamen AI'nin nitel kararına bırakılmıştı ve gereksinimler "düz liste" idi. Çözüm: (1) `alternative_group` ile alternatifler tek birim (V12 + `AlternativeGroups`, `TechnicalScoreCalculator`); (2) `TechnologyCatalog` + `RequirementEvidenceGuard` ile ilişkili teknoloji en fazla PARTIAL, kanıt türü (`evidence_basis`: DIRECT/SELF_RATED/RELATED/NONE) ayrı; (3) ilanda geçip çıkarılmayan katalog teknolojileri eklenir ve "X or Y" kardeşleri gruba katılır; (4) aynı teknoloji iki adla puanlanmaz (katalog anahtarıyla tekilleştirme); (5) `CvClaimGuard`: şişirici niteleyici, kıdem/unvan, mimari iddia ve profilde doğrudan kanıtı olmayan teknolojiler; özet için kanıt alıntısı zorunlu; (6) ilan gereksinimi ya da profil dışı teknoloji içeren aksiyonlar atılır, öğrenme önerisi yalnızca karşılanmamış ilan gereksinimi için. Ders: sınır yalnızca prompt'ta değil, deterministik katmanda da olmalı; ama katalog dışı teknolojiler hâlâ yalnızca AI kararına bağlıdır (bilinen sınır).

## #48 — Katalog anahtarıyla tekilleştirme farklı gereksinimleri birleştirdi (Sprint 7 Final Quality)
İlk katalogda "C#" ve "ASP.NET Core" aynı girdideydi; tekilleştirme ikisini tek gereksinime indirip puanı değiştirdi (yakalayan: mevcut modül testi). C# ve .NET ayrı girdilere bölündü. Ayrıca `Set.of` ile tanımlanan ilişkili teknolojilerin sırası belirsizdi ("Spring Boot" yerine "Spring" yazılıyordu); `List.of` ile deterministik sıra.

## #49 — Tek giriş alanı: uzun URL doğrulaması ve genel hata mesajı (Sprint 7 Final Quality, ÇÖZÜLDÜ)
`url` alanı `@Size(max=500)` olduğundan uzun LinkedIn bağlantıları "Request body contains invalid fields" ile reddediliyordu. Çözüm: tek `input` alanı (bağlantı/metin otomatik ayrılır), `SmartInput` takip parametrelerini ve #fragment'ı temizler, sınır genişletildi, LinkedIn için ağ isteği yapılmadan sabit mesaj, `GlobalExceptionHandler` alan bazlı mesaj üretir. Saklanan URL yalnızca ≤ 500 karakterse yazılır.

## #50 — Eski kurallarla üretilen sonuç cache'ten dönüyordu (Final Release Fix, ÇÖZÜLDÜ)
Dashboard cache kontrolü yalnızca profil hash'ini karşılaştırıyordu. Çözüm: sürümlerin tamamını içeren cache anahtarı ile arama ve backend kuralları için ayrı `AnalysisRules.VERSION`. Kural/prompt davranışı değiştiğinde bu sürümler artırılmalıdır.

## #51 — Avantaj bölümündeki teknolojiler gereksinim sayılıyordu (Final Release Fix, ÇÖZÜLDÜ)
Katalog tamamlaması tüm ilan metnini tarıyordu. Çözüm: `JobPostingContext` gereksinim dışı bölüm/cümleleri maskeler. Sezgisel bir yöntemdir; tanınmayan başlıklar kaçabilir.
