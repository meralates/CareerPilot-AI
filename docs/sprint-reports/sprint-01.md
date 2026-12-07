# Sprint 1 Raporu — Infrastructure & Foundation

**Tarih:** 2026-12-07
**Süre:** ~1 oturum (doküman planında 5–6 saat öngörülmüştü)

## Kabul kriterleri — durum

| Kriter | Durum | Kanıt |
|---|---|---|
| Backend başarıyla ayağa kalkmalı | ✅ | `Started CareerPilotBackendApplication in 5.57 seconds` (hem yerel JDK 21 hem Docker ile) |
| Frontend başarıyla ayağa kalkmalı | ✅ | Vite dev server + Docker/nginx, tarayıcıda görsel doğrulandı |
| PostgreSQL bağlantısı çalışmalı | ✅ | HikariCP bağlantısı kuruldu, `jdbc:postgresql://localhost:5433/careerpilot` |
| Flyway migration başarılı olmalı | ✅ | `Successfully applied 1 migration to schema "public", now at version v1` |
| Health-check endpoint çalışmalı | ✅ | `GET /actuator/health` → `200 {"status":"UP"}`, herkese açık |
| Temel giriş ve erişim kontrolü çalışmalı | ✅ | Login (doğru/yanlış şifre), korumalı endpoint (tokensız 403, geçersiz token 403, geçerli token ile istek işleniyor) |
| Responsive sayfa iskeleti görüntülenebilmeli | ✅ | Masaüstü sidebar + mobil (375×812) hamburger/slide-over, tarayıcıda doğrulandı |
| Docker Compose ile sistem çalıştırılabilmeli | ✅ | `docker compose up -d --build` — 3 konteyner de healthy/200 |
| Test sonuçları gerçek çıktılarla doğrulanmalı | ✅ | Backend 5/5, Frontend 2/2 — aşağıda tam çıktı |
| API anahtarları/şifreleri repoya eklenmemeli | ✅ | `.env` gitignore'da; `git status` ile doğrulandı, yalnızca `.env.example` izlenir |

**Sprint 1 kabul kriterlerinin tamamı karşılandı.**

## Test sonuçları (gerçek çıktı)

### Backend — `./mvnw test`
```
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0 -- in com.careerpilot.security.AuthControllerTest
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 -- in com.careerpilot.CareerPilotBackendApplicationTests
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```
Testler: giriş (doğru şifre → JWT döner), giriş (yanlış şifre → 401), korumalı endpoint tokensız (403), `/actuator/health` herkese açık (200).

### Frontend — `npx vitest run`
```
 Test Files  1 passed (1)
      Tests  2 passed (2)
```
Testler: kimliksiz ziyaretçi `/login`'e yönlendiriliyor; `localStorage`'da token varken Dashboard + sidebar render ediliyor.

## Oluşturulan dosyalar (özet)

```
CLAUDE.md, .env.example, .gitignore, docker-compose.yml
docs/{ARCHITECTURE,DATABASE,API,DEVELOPMENT_LOG,CHALLENGES}.md
docs/decisions/0001-0005 (ADR'ler)
docs/sprint-reports/sprint-01.md
docs/CareerPilot_AI_Proje_Dokumani_v0.3.{docx,md}
backend/  — Spring Boot 4.0.10 / Java 21, 10 modül, 20 entity, V1 Flyway migration,
            JWT auth (5 sınıf), OpenAPI config, GlobalExceptionHandler, 2 test sınıfı,
            Dockerfile, pom.xml
frontend/ — Vite + React 19 + TS7, Tailwind v4, 8 sayfa, AppLayout + AuthContext,
            vite-plugin-pwa, 1 test dosyası, Dockerfile, nginx.conf
```

Tam dosya listesi için `git status` / `git add -A --dry-run` kullanılabilir (henüz commit yapılmadı).

## Nasıl çalıştırılır

```bash
# 1) .env dosyasını hazırla (bkz. .env.example)
cp .env.example .env
# APP_AUTH_PASSWORD_HASH ve APP_JWT_SECRET değerlerini doldur (README.md'de komutlar var)

# 2) Tüm sistemi Docker Compose ile ayağa kaldır
docker compose up -d --build

# 3) Doğrula
curl http://localhost:8080/actuator/health
open http://localhost:5173
```

Yerel (Docker dışı) geliştirme komutları için `README.md`.

## Karşılaşılan problemler
Bkz. [`docs/CHALLENGES.md`](../CHALLENGES.md) — 12 madde, en önemlileri: start.spring.io'nun artık Spring Boot 3.x üretememesi (Boot 4'e geçiş), Spring Security 7 API kırılmaları, Docker ağ adres havuzu tükenmesi, ve bir BCrypt hash transkripsiyon hatasının bağımsız doğrulama ile yakalanması.

## Alınan teknik kararlar
Bkz. [`docs/decisions/`](../decisions/) — 5 ADR (JDK/Boot sürümü, Postgres portu/Docker ağı, tek kullanıcılı auth stratejisi, şema ilişki yönleri/silme davranışları, Calendar/Insights query-time aggregation).

## Sprint 2'ye devreden açık noktalar
- Profile/Job/Network/Analysis/Roadmap modüllerinin repository/service/controller katmanları henüz yok (yalnızca entity + şema).
- AI modülü (OpenRouter client) implementasyonu yok — Sprint 3.
- PDF metin çıkarma kodu yok (bağımlılık hazır) — Sprint 2/3.
- Kesin AI modeli henüz seçilmedi (ortam değişkeni olarak hazır, değeri boş).

## Kapanış öncesi kalite ve güvenlik kontrolü (2026-12-07, ikinci geçiş)

Sprint 1 kapatılmadan önce talep üzerine yapılan ek kontrol ve bulgular:

| Kontrol | Sonuç |
|---|---|
| Docker servis sağlık durumu | ✅ `postgres` (healthy), `backend` (200/actuator/health), `frontend` (200) — `docker compose up -d --build` ile yeniden doğrulandı |
| Backend testleri (tekrar) | ✅ `Tests run: 5, Failures: 0, Errors: 0` |
| Frontend testleri (tekrar) | ✅ `Test Files 1 passed, Tests 2 passed` |
| Git içinde `.env`/sır/kişisel veri taraması | ✅ `.env` gitignore'da ve `git add -A --dry-run` çıktısında yok; gerçek JWT secret, bcrypt hash ve kullanıcı e-postası için yapılan `grep` taramaları **sıfır eşleşme** verdi |
| JWT expiration | ✅ `APP_JWT_EXPIRATION_SECONDS` ile konfigüre edilir (varsayılan 12 saat), kodda sabit değil |
| Password hashing | ✅ BCrypt (`BCryptPasswordEncoder`), düz metin şifre hiçbir yerde tutulmaz |
| CORS | 🔧 **Düzeltildi** — `allowCredentials` `true`→`false` (cookie kullanılmadığı için gereksizdi); origin zaten `APP_CORS_ALLOWED_ORIGINS` ile sınırlıydı |
| Korumalı endpoint yapılandırması | ✅ Tokensız/geçersiz token → 403; yalnızca `/api/auth/login`, `/actuator/health`, OpenAPI/Swagger yolları herkese açık |
| Docker servislerinin yerel erişimle sınırlı olması | 🔧 **Düzeltildi** — port eşlemeleri `0.0.0.0` yerine `127.0.0.1`'e sabitlendi (`docker compose port` ile doğrulandı), aksi halde yerel ağdaki diğer cihazlar erişebilirdi |
| PWA'nın hassas API yanıtlarını cache'lememesi | ✅ Üretilen `dist/sw.js` incelendi — precache listesinde yalnızca 6 statik dosya var, `/api` için hiçbir referans yok, tek `registerRoute` (SPA navigasyon fallback'i) `denylist: [/^\/api\//]` ile API yollarını açıkça dışlıyor |
| Beklenmeyen hataların loglanması | 🔧 **Düzeltildi** — `GlobalExceptionHandler`'ın genel yakalayıcısı hiç loglamıyordu; SLF4J `log.error(...)` eklendi (istemci yanıtı değişmedi, hâlâ genel mesaj) |

3 bulgu düzeltildi (CORS, port binding, loglama eksikliği); hiçbiri mevcut davranışı veya tasarımı değiştirmedi, yalnızca sertleştirme. Düzeltme sonrası tüm testler ve Docker Compose yeniden doğrulandı (yukarıdaki tablo). Detaylı gerekçeler: `docs/decisions/0002-...` ve `docs/decisions/0003-...` güncellemeleri.

## Kullanıcı testi öncesi ek düzeltmeler (2026-12-07, üçüncü geçiş)

Kullanıcının kendi testine başlamadan önce talep ettiği iki ek iyileştirme uygulandı:

1. **401 vs 403 ayrımı.** Eksik/geçersiz/süresi dolmuş JWT artık **401**, kimliği doğrulanmış ama yetkisi yetersiz istek **403** döner (önceden ikisi de 403'tü). `JwtAuthenticationEntryPoint` + `JwtAccessDeniedHandler` eklendi, `SecurityConfig` güncellendi. 3 yeni/güncellenen test: `protectedEndpointWithoutTokenIsUnauthorized`, `protectedEndpointWithInvalidTokenIsUnauthorized`, `protectedEndpointWithInsufficientRoleIsForbidden` (`@WithMockUser` ile). Detay: `docs/decisions/0003-...`.
2. **Güvenli şifre belirleme.** Önceki yöntem şifreyi komut satırı argümanı olarak alıyordu (shell geçmişine yazılırdı). `PasswordHashGeneratorRunner` kaldırıldı; yerine `backend/scripts/set-password.sh` (gizli `read -s` istemi + stdin pipe, `ps`/log/history'de asla görünmez) ve bağımsız bir CLI aracı (`GeneratePasswordHash`, Spring'den bağımsız) eklendi. Script, üretilen özeti doğrudan `.env`'e yazar.

Ayrıca küçük bir tutarlılık düzeltmesi: yeni 401/403 yanıtlarındaki `timestamp` alanı ilk sürümde sayısal (epoch) formatındaydı, uygulamanın geri kalanıyla tutarlı olması için ISO-8601 string'e çevrildi.

**Doğrulama (bu geçişte):**
- Backend testleri: `Tests run: 7, Failures: 0, Errors: 0` (4 → 7, yeni 401/403 testleri dahil)
- Frontend testleri: `Test Files 1 passed, Tests 2 passed` (değişmedi)
- Docker: yalnızca `backend` yeniden build edilip restart edildi (`docker compose up -d --build backend`); `postgres` ve `frontend` kesintisiz çalışmaya devam etti
- `curl` ile manuel doğrulama: tokensız → 401, geçersiz token → 401, geçerli login → 200, health → 200 (hepsi gerçek çıktıyla, bu raporun üstünde gösterildi)

## Onay bekleyen adımlar
Kullanıcı onayı olmadan: **commit, push, deployment yapılmadı.** Sprint 2'ye geçilmedi.
