# API Sözleşmesi

Canlı, kaynak-kod-üretimli sözleşme: backend çalışırken `http://localhost:8080/swagger-ui.html` (insan arayüzü) ve `http://localhost:8080/v3/api-docs` (OpenAPI JSON). Bu doküman, Sprint 1'de mevcut olan uç noktaların el yazımı özetidir.

## Genel kurallar

- Taban URL: `http://localhost:8080`
- Kimlik doğrulama: `Authorization: Bearer <jwt>` (login hariç tüm uç noktalarda zorunlu)
- **401 Unauthorized**: token eksik, bozuk, imzası geçersiz veya süresi dolmuş.
- **403 Forbidden**: token geçerli (kimlik doğrulandı) ama istenen kaynak için yetki yetersiz.
- Hata gövdesi (tüm 4xx/5xx için ortak): bkz. `com.careerpilot.common.ApiError`

```json
{
  "timestamp": "2026-12-07T17:26:08.37Z",
  "status": 404,
  "error": "Not Found",
  "message": "No endpoint matches this request",
  "details": []
}
```

## Mevcut uç noktalar (Sprint 1)

### `POST /api/auth/login`
Herkese açık.

Request:
```json
{ "username": "admin", "password": "..." }
```

Response `200`:
```json
{ "token": "eyJ...", "tokenType": "Bearer", "expiresInSeconds": 43200 }
```

Response `401`: şifre/kullanıcı adı hatalı (gövde boş).

### `GET /actuator/health`
Herkese açık. `{ "status": "UP" }`.

### `GET /v3/api-docs`, `GET /swagger-ui.html`
Herkese açık — OpenAPI şeması ve Swagger UI.

## Planlanan uç noktalar (Sprint 2+)

Aşağıdaki modüller için CRUD uç noktaları Sprint 2'de eklenecek ve bu dosyada güncellenecektir:

| Modül | Taban yol (öneri) |
|---|---|
| Profile / Resume / Skill / Project | `/api/profile`, `/api/resumes`, `/api/skills`, `/api/projects` |
| Job / Application | `/api/jobs`, `/api/applications` |
| Network | `/api/contacts`, `/api/categories` |
| Analysis (Sprint 3) | `/api/job-analyses`, `/api/preparations` |
| Calendar | `/api/calendar` (query-time aggregation, salt okunur + manuel etkinlik CRUD) |
| Insights | `/api/insights` (salt okunur, dinamik hesaplama) |
| Roadmap (Sprint 3) | `/api/roadmaps` |

Bu uç noktaların kesin request/response şemaları, Sprint 2 başında ilgili entity'lere karşılık gelen DTO'lar yazıldığında netleşecek ve springdoc-openapi üzerinden otomatik güncellenecektir.
