# CareerPilot AI

AI destekli kişisel kariyer yönetimi ve profesyonel network platformu. İş arama, başvuru takibi, CV optimizasyonu, teknik portföy/yetkinlik gelişimi ve kariyer analizi tek platformda birleştirilir.

Gereksinim kaynağı: [`docs/CareerPilot_AI_Proje_Dokumani_v0.3.docx`](docs/CareerPilot_AI_Proje_Dokumani_v0.3.docx) ([Markdown kopyası](docs/CareerPilot_AI_Proje_Dokumani_v0.3.md)). Proje kuralları ve onaylanan teknik kararlar için [`CLAUDE.md`](CLAUDE.md).

## Teknoloji yığını

| Katman | Teknoloji |
|---|---|
| Backend | Java 21, Spring Boot 4.0.10, Maven + Maven Wrapper, modüler monolit |
| Frontend | React 19, TypeScript, Vite, Tailwind CSS v4, shadcn/ui bileşenleri |
| Veritabanı | PostgreSQL 16 (Flyway migration) |
| AI | OpenRouter API (model konfigüre edilebilir) |
| PDF | Apache PDFBox |
| DevOps | Docker, Docker Compose |

Mimari detaylar: [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) · Veri modeli: [`docs/DATABASE.md`](docs/DATABASE.md) · API: [`docs/API.md`](docs/API.md)

## Gereksinimler

- Docker Desktop (en kolay çalıştırma yolu)
- Yerel (Docker dışı) backend geliştirme için: JDK 21 (`brew install openjdk@21`)
- Yerel frontend geliştirme için: Node.js 22+

## Hızlı başlangıç (Docker Compose)

```bash
cp .env.example .env
```

`.env` içinde `APP_JWT_SECRET`'i doldurun:

```bash
openssl rand -base64 48
```

Çıktıyı `APP_JWT_SECRET=...` olarak yazın. Diğer ayarlar:

- `APP_LEGACY_EMAIL`: örnek değeriyle bırakın; **boş olursa ilk açılışta veritabanı migration'ı (V9) durur**. Kayıt olacağınız e-postadan farklı olmalıdır.
- `OPENROUTER_API_KEY` ve `OPENROUTER_MODEL`: AI özellikleri için gerekir. Boşken uygulamanın geri kalanı çalışır, AI uç noktaları "not configured" döner.

```bash
docker compose up -d --build
```

- Backend: http://localhost:8080 (health: `/actuator/health`, API docs: `/swagger-ui.html`)
- Frontend: http://localhost:5173 — ilk girişte **Create an account** ile hesap açın (parola en az 8 karakter, bir harf ve bir rakam)
- PostgreSQL: `localhost:5433` (host portu — container içinde standart 5432; yerel 5432 başka bir Postgres kurulumu tarafından kullanıldığı için bu port seçildi, bkz. `docs/decisions/0002-...`)

## Yerel geliştirme (Docker dışı)

### Backend

```bash
docker compose up -d postgres   # yalnızca veritabanı
cd backend
set -a && source ../.env && set +a
export JAVA_HOME="$(brew --prefix openjdk@21)/libexec/openjdk.jdk/Contents/Home"
./mvnw spring-boot:run
```

Testler (çalışan PostgreSQL ve yukarıdaki ortam değişkenleri gerekir; gerçek AI çağrısı olmaması için AI değişkenleri boşaltılır):

```bash
OPENROUTER_API_KEY= OPENROUTER_MODEL= ./mvnw test
```

### Frontend

```bash
cd frontend
npm install
npm run dev
```

Testler: `npx vitest run` · Build: `npm run build`

## Kimlik doğrulama (JWT) — frontend tarafı

- Çok kullanıcılı e-posta/parola kimliği (ADR-0006); her kayıt sahibine bağlıdır. Giriş veya kayıt (`POST /api/auth/login|register`) başarılı olduğunda dönen JWT, tarayıcının **`localStorage`**'ında `careerpilot_token` anahtarıyla saklanır (bkz. `frontend/src/lib/apiClient.ts`).
- Her API isteğinde `apiFetch` bu token'ı `localStorage`'dan okuyup `Authorization: Bearer <token>` header'ı olarak ekler.
- Sunucu `401` (eksik/geçersiz/süresi dolmuş token) döndürürse `apiFetch` otomatik olarak `localStorage`'daki token'ı temizler; kullanıcı bir sonraki korumalı sayfa isteğinde `/login`'e yönlendirilir (`ProtectedRoute`).
- Oturum çerez (cookie) tabanlı değildir — bu yüzden CSRF koruması gerekmez ve backend'de devre dışı bırakılmıştır (bkz. `docs/decisions/0006-...`).
- Settings sayfasından parola değiştirilince önceden verilmiş diğer oturumlar geçersiz olur.
- `localStorage` sekmeler arası kalıcıdır ve sayfa yenilemede kaybolmaz; tarayıcı kapatılıp açılsa da (oturum süresi dolana kadar) kullanıcı tekrar giriş yapmak zorunda kalmaz.

## Proje yapısı

```
backend/   — Spring Boot API (package-by-feature: profile, job, network, analysis,
             calendar, insights, roadmap, ai, security, common)
frontend/  — React + Vite SPA/PWA
docs/      — mimari, veri modeli, API sözleşmesi, teknik kararlar, sprint raporları
```

## Durum

Sprint 1–7 ve kullanıcı kabul düzeltmeleri tamamlandı. Güncel durum: [`docs/PROJECT_STATUS.md`](docs/PROJECT_STATUS.md) · Sprint raporları: [`docs/sprint-reports/`](docs/sprint-reports/). Deployment yapılmamıştır; uygulama yerelde çalıştırılır.
