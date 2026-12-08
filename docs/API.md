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

## Sprint 2'de eklenen uç noktalar

Tüm uç noktalar `Authorization: Bearer <jwt>` gerektirir (aksi belirtilmedikçe). Tam request/response şemaları için canlı OpenAPI spec'ine bakın (`/v3/api-docs`) — bu tablo yalnızca modül/taban-yol özetidir.

| Modül | Uç noktalar |
|---|---|
| **Profile** | `GET/PUT /api/profile` (tek satır, ilk erişimde otomatik oluşturulur) |
| **Education** | `GET/POST /api/education`, `PUT/DELETE /api/education/{id}` |
| **Work Experience** | `GET/POST /api/work-experience`, `PUT/DELETE /api/work-experience/{id}` |
| **Certificates** | `GET/POST /api/certificates`, `PUT/DELETE /api/certificates/{id}` |
| **Skills** | `GET/POST /api/skills` (filtreler: `category`, `currentLevel`, `learningStatus`), `PUT/DELETE /api/skills/{id}` |
| **Projects** | `GET/POST /api/projects`, `GET/PUT/DELETE /api/projects/{id}` (çoka-çok `relatedSkillIds`) |
| **Resumes (CV)** | `GET /api/resumes`, `POST /api/resumes?type=MASTER\|APPLICATION` (multipart PDF), `POST /api/resumes/manual`, `PUT /api/resumes/{id}/extracted-text`, `GET /api/resumes/{id}/file` (kimlik doğrulamalı dosya indirme), `DELETE /api/resumes/{id}` |
| **Job Postings** | `GET /api/jobs` (sayfalı arama: `search`, `seniority`, `workMode`), `POST /api/jobs`, `GET/PUT/DELETE /api/jobs/{id}`, `GET /api/jobs/{id}/contacts` (aynı şirketteki network kişileri) |
| **Applications** | `GET /api/applications?jobPostingId=`, `POST /api/applications`, `GET/PUT/DELETE /api/applications/{id}`, `PATCH /api/applications/{id}/status` (serbest sıralı 7 durum + otomatik tarihli geçmiş) |
| **Categories** | `GET/POST /api/categories`, `DELETE /api/categories/{id}` (5 varsayılan kategori seed edilir) |
| **Contacts** | `GET /api/contacts` (arama: `search`, `categoryId`), `POST /api/contacts`, `GET/PUT/DELETE /api/contacts/{id}` |
| **Interactions** | `GET/POST /api/contacts/{contactId}/interactions`, `PUT/DELETE /api/contacts/{contactId}/interactions/{id}` |
| **Referrals** | `GET/POST /api/contacts/{contactId}/referrals`, `PUT/DELETE /api/contacts/{contactId}/referrals/{id}` |

Toplam: **31 uç nokta** (login dahil). Tam liste ve şemalar: `curl http://localhost:8080/v3/api-docs` veya `http://localhost:8080/swagger-ui.html`.

## Sprint 3A'da eklenen uç noktalar (AI Infrastructure & CV Parsing)

| Modül | Uç noktalar |
|---|---|
| **Languages** | `GET/POST /api/languages`, `PUT/DELETE /api/languages/{id}` |
| **AI CV Parsing** | `POST /api/resumes/{resumeId}/parse` (`?force=true` önbelleği atlar), `GET /api/resumes/{resumeId}/parse/latest`, `POST /api/resumes/{resumeId}/parse/{parseResultId}/apply` |

### `POST /api/resumes/{resumeId}/parse`
İlgili `Resume`'un `extractedText`'ini AI ile ayrıştırır ve bir onay/önizleme bekleme kaydı (`ResumeParseResult`) döner — **hiçbir profil kaydı (Education/WorkExperience/Skill/...) doğrudan oluşturulmaz**. Aynı resume/model/prompt sürümü için önceden başarılı bir sonuç varsa (ve `force=true` verilmemişse) AI tekrar çağrılmadan önbellekten döner.

Response `200` (başarılı):
```json
{
  "id": 12, "resumeId": 3, "status": "SUCCESS", "modelUsed": "...", "promptVersion": "v1",
  "extractedData": { "education": [...], "workExperience": [...], "internships": [...],
                      "technicalSkills": [...], "projects": [...], "certifications": [...], "languages": [...] },
  "errorMessage": null, "inputTokens": 820, "outputTokens": 410, "createdAt": "2026-12-08T..."
}
```

Hata durumları: `400` (CV'de henüz çıkarılmış metin yok), `503` (AI yapılandırılmamış — `OPENROUTER_API_KEY`/`OPENROUTER_MODEL` boş), `429` (hız sınırı aşıldı), `504` (AI zaman aşımı), `502` (AI sağlayıcı hatası veya yanıt şema doğrulamasından geçemedi). Bu durumların hepsinde uygulamanın diğer tüm uç noktaları normal çalışır.

### `POST /api/resumes/{resumeId}/parse/{parseResultId}/apply`
Yalnızca **kullanıcının gönderdiği** (`ApplyParseRequest` gövdesindeki) alt küme, mevcut Education/WorkExperience/Certificate/Skill/Project/Language `POST` uç noktalarıyla **aynı doğrulama kurallarıyla** yeni kayıt olarak eklenir. `workExperience` listesi hem "Work Experience" hem "Internships" için kullanılır (`employmentType` ile ayrılır). Mevcut hiçbir profil kaydı güncellenmez/silinmez. Yalnızca `status: SUCCESS` bir `parseResultId` için çalışır (`400` aksi halde).

Response `200`:
```json
{ "educationCreated": 1, "workExperienceCreated": 2, "certificatesCreated": 0, "skillsCreated": 3, "projectsCreated": 1, "languagesCreated": 1 }
```

## Planlanan uç noktalar (Sprint 3B+)

| Modül | Taban yol (öneri) |
|---|---|
| Analysis (AI destekli iş ilanı analizi, CV optimizasyonu) | `/api/job-analyses`, `/api/preparations` |
| Calendar | `/api/calendar` (query-time aggregation, salt okunur + manuel etkinlik CRUD) |
| Insights | `/api/insights` (salt okunur, dinamik hesaplama) |
| Roadmap | `/api/roadmaps` |
