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
**Durum:** **Düzeltilmedi** — kullanıcı talebiyle bu kapanış geçişinde kapsam genişletilmedi (yalnızca CV Optimizer/Interview Preparation kapanış kontrolleri yapıldı). `docs/PROJECT_STATUS.md`'deki Sprint 3E kontrol listesine eklendi.
**Ders:** `GlobalExceptionHandler`'ın `Exception.class` genel yakalayıcısı, Spring MVC'nin kendi iyi-bilinen istisnalarını (`NoResourceFoundException`, şimdi de `HttpRequestMethodNotSupportedException`) doğru HTTP durum koduna çevirmek yerine hepsini `500`'e düşürme riski taşıyor — ileride benzer bir Spring MVC istisnasıyla karşılaşılırsa aynı kalıp (özel `@ExceptionHandler` eklemek) uygulanmalı.
