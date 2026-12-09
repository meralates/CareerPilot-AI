# ADR-0003: Tek kullanıcılı authentication stratejisi

**Durum: ESKİDİ (superseded) — ADR-0006 ile çok kullanıcılı kimliğe geçildi (2026-12-09).**

**Tarih:** 2026-12-07

## Bağlam
Onaylanan kural: "Spring Security ile basit ve güvenli tek kullanıcılı authentication uygulanacak. Registration, OAuth ve forgot password kapsam dışı." Proje tek kullanıcılı bir kişisel araç olduğu için tam bir kullanıcı/rol yönetim sistemi gereksiz karmaşıklık olurdu.

## Karar
- Veritabanında **kullanıcı tablosu yoktur**. Tek kullanıcının adı ve BCrypt şifre özeti `APP_AUTH_USERNAME` / `APP_AUTH_PASSWORD_HASH` ortam değişkenlerinden okunur ve `InMemoryUserDetailsManager`'a yüklenir (`SecurityUserConfig`).
- Giriş, `POST /api/auth/login` → `AuthenticationManager` (`DaoAuthenticationProvider` + `BCryptPasswordEncoder`) → başarılıysa HS256 imzalı, stateless bir JWT (`JwtService`, süre `APP_JWT_EXPIRATION_SECONDS`, varsayılan 12 saat).
- `JwtAuthenticationFilter`, her isteği `Authorization: Bearer` header'ından doğrular; oturum/cookie yoktur (`SessionCreationPolicy.STATELESS`), CSRF devre dışı (JWT bazlı API'lerde standart yaklaşım).
- Şifre/anahtar **hiçbir zaman kaynak kodda veya veritabanında düz metin ya da örnek değer olarak yoktur**; `.env` dosyası `.gitignore` ile repo dışında tutulur.
- Şifre özetini üretmek için ayrı bir araç gerekti (bkz. "Güncelleme" bölümü — ilk sürümdeki `PasswordHashGeneratorRunner` yaklaşımı güvenlik nedeniyle değiştirildi).

## Sonuçlar
- Kapsam dışı bırakılanlar (registration, OAuth, forgot-password, çoklu kullanıcı, rol/izin sistemi) bilinçli olarak eklenmedi; ileride çok kullanıcılı bir sürüm gerekirse bu katman (`security` modülü) yeniden tasarlanmalı — bu, dokümanın P1/sonraki iterasyon listesindeki "çok kullanıcılı üyelik" maddesiyle tutarlıdır ve kapsam dışıdır.
- `APP_JWT_SECRET` en az 32 byte olmalı; `JwtService` bunu başlangıçta doğrular ve kısa bir sırda **fail-fast** olarak uygulamayı başlatmaz — production'da zayıf bir sırrın fark edilmeden kullanılmasını önler.
- JWT süresi `APP_JWT_EXPIRATION_SECONDS` ile konfigüre edilir, varsayılan 12 saat (43200s) — tek kullanıcılı yerel bir araç için makul, kodda sabitlenmemiştir.

## Güncelleme (2026-12-07, Sprint 1 kapanış güvenlik kontrolü)
- **CORS**: `allowCredentials` `true`'dan `false`'a çekildi. Kimlik doğrulama cookie/session değil, istemcinin elle eklediği `Authorization: Bearer` header'ı ile taşınıyor; tarayıcı credential'larına (cookie) hiç ihtiyaç yok, bu yüzden `allowCredentials(true)` gereksiz bir izindi. `allowedOrigins` zaten yalnızca `APP_CORS_ALLOWED_ORIGINS` (varsayılan `http://localhost:5173`) ile sınırlı.
- **Hata loglama**: `GlobalExceptionHandler`'ın genel `Exception` yakalayıcısı hiçbir şey loglamıyordu — sunucu tarafında beklenmeyen hatalar sessizce kayboluyordu. SLF4J logger eklendi (`log.error(...)`); istemciye dönen mesaj hâlâ genel ve bilgi sızdırmıyor, yalnızca sunucu log'una tam yığın izi düşüyor.

## Güncelleme (2026-12-07, kullanıcı testi öncesi — 401/403 ayrımı ve güvenli şifre belirleme)

**401 vs 403 ayrımı.** Önceden, eksik/geçersiz token ile korumalı bir endpoint'e erişim **403** dönüyordu (Spring Security'nin bu konfigürasyon için varsayılanı). Artık doğru REST semantiği uygulanıyor:
- `JwtAuthenticationEntryPoint` (yeni) → eksik, bozuk, imzası geçersiz veya **süresi dolmuş** JWT için **401 Unauthorized**.
- `JwtAccessDeniedHandler` (yeni) → kimliği doğrulanmış ama yetkisi yetersiz istek için **403 Forbidden**.
- Bunu mümkün kılmak için `anyRequest().authenticated()` → `anyRequest().hasRole("USER")` yapıldı ve `HttpSecurity.exceptionHandling(...)` ile her iki handler bağlandı. Spring Security'nin kendi iç mekanizması (`ExceptionTranslationFilter`) zaten anonim/kimliksiz principal'ları entry point'e (401), gerçekten authenticated ama rolü yetersiz principal'ları access-denied handler'a (403) yönlendirir — biz yalnızca iki handler'ı sağladık.
- Testler güncellendi: `protectedEndpointWithoutTokenIsUnauthorized`, `protectedEndpointWithInvalidTokenIsUnauthorized` (401), `protectedEndpointWithInsufficientRoleIsForbidden` (`@WithMockUser(roles = "GUEST")` ile, 403).

**Güvenli şifre belirleme.** Önceki yöntem (`./mvnw spring-boot:run -Dspring-boot.run.profiles=tools -Dspring-boot.run.arguments=<şifre>`) şifreyi bir **komut satırı argümanı** olarak alıyordu — bu, şifrenin shell geçmişine (`~/.zsh_history` vb.) yazılması anlamına gelir, kabul edilemez bir sızıntı. Değiştirildi:
- `PasswordHashGeneratorRunner` (Spring `CommandLineRunner`) **kaldırıldı**.
- Yerine bağımsız, Spring context'i hiç başlatmayan bir araç eklendi: `GeneratePasswordHash` (`com.careerpilot.security.tools`) — yalnızca `main()` metodu olan, hiçbir Spring anotasyonu taşımayan düz bir sınıf; şifreyi yalnızca **stdin**'den okur.
- `backend/scripts/set-password.sh`: şifreyi `read -s` ile gizli (ekrana yazdırmadan) iki kez sorar, eşleşmezse durur, `GeneratePasswordHash`'e bir **here-string** (`<<<`) ile aktarır (asla bir process argümanı veya ortam değişkeni olarak değil — `ps`/`ps eww` çıktısında görünmez), üretilen özeti doğrudan `.env`'e yazar.
- Sonuç: şifre hiçbir noktada shell geçmişine, `ps` çıktısına veya log dosyasına düşmez.
