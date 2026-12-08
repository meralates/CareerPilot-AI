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

## Sprint 3B'de eklenen uç noktalar (AI Job Compatibility Analysis — FR-04)

| Modül | Uç noktalar |
|---|---|
| **AI Job Analysis** | `POST /api/jobs/{jobId}/analysis` (`?force=true` önbelleği atlar), `GET /api/jobs/{jobId}/analysis` (en son analiz) |

### `POST /api/jobs/{jobId}/analysis`
İlgili `JobPosting.fullText`'i, kullanıcının Master CV'si ve onaylanmış profil verisiyle (Education/WorkExperience/Skill/Project/Certificate/Language) AI ile karşılaştırır. AI yalnızca gereksinimleri çıkarır ve her biri için nitel bir eşleştirme durumu (`matchStatus`) üretir — **Technical Match Score backend'de deterministik olarak hesaplanır**, AI hiçbir puan üretmez. Aynı ilan metni/model/prompt sürümü/profil durumu için önceden başarılı bir sonuç varsa (ve `force=true` verilmemişse) AI tekrar çağrılmadan önbellekten döner.

Response `200`:
```json
{
  "id": 7, "jobPostingId": 3, "resumeId": 1, "status": "SUCCESS",
  "modelUsed": "...", "promptVersion": "v1",
  "technicalScore": 66.67, "coverageRate": 100.0,
  "experienceEligibility": "MISSING", "educationEligibility": null, "languageEligibility": null,
  "outdated": false, "errorMessage": null, "inputTokens": 820, "outputTokens": 410,
  "createdAt": "2026-12-08T...",
  "requirements": [
    { "id": 1, "category": "SKILL", "name": "Java", "description": "...", "importance": "MANDATORY",
      "minimumLevel": "5+ years", "matchStatus": "MET",
      "sourceEvidence": "5+ years of Java required", "userEvidence": "5 years of Java experience", "weight": 2.00 }
  ],
  "disclaimer": "The Technical Match Score reflects textual/skill overlap only. It is not a hiring probability and does not guarantee an interview or offer."
}
```

**Puanlama formülü (FR-04):** Technical Match Score yalnızca `SKILL`/`CERTIFICATION`/`SOFT_SKILL` kategorilerinden hesaplanır — ağırlık `MANDATORY`=2, `PREFERRED`/`UNSPECIFIED`=1; karşılanma katsayısı `MET`=1, `PARTIAL`=0.5, `MISSING`=0; `UNVERIFIED` gereksinimler hem paydan hem paydadan tamamen dışlanır (yeterli kanıt yoksa puana karışmaz). `EXPERIENCE`/`EDUCATION`/`LANGUAGE` kategorileri bu puana hiç girmez — her biri için o kategorideki zorunlu gereksinimlerin en kötü durumu ayrı bir "eligibility" alanında döner (o kategoride hiç zorunlu gereksinim yoksa `null`). `matchStatus=MISSING|UNVERIFIED` olan bir gereksinimde `userEvidence` her zaman `null`'dır (backend tarafında zorunlu kılınır).

Hata durumları: `400` (profilde Master CV yok), `404` (ilan bulunamadı), `503`/`429`/`504`/`502` (AI yapılandırma/hız sınırı/zaman aşımı/sağlayıcı-şema hataları — bkz. Sprint 3A bölümü, aynı `ai` altyapısı kullanılır).

### `GET /api/jobs/{jobId}/analysis`
En son analizi döner. Bu çağrı sırasında güncel ilan metni + profil durumu ile saklanan analizin önbellek anahtarı karşılaştırılır; uyuşmuyorsa (ilan veya profil o analizden sonra değiştiyse) `outdated: true` olarak işaretlenip öyle döner — yeniden AI çağrısı yapılmaz, yalnızca bir bayrak güncellenir. Hiç analiz yapılmamışsa `404`.

## Planlanan uç noktalar (Sprint 3C+)

| Modül | Taban yol (öneri) |
|---|---|
| CV Optimizer / Interview Prep (FR-09/FR-10) | `/api/preparations` |
| Calendar | `/api/calendar` (query-time aggregation, salt okunur + manuel etkinlik CRUD) |
| Insights | `/api/insights` (salt okunur, dinamik hesaplama) |
| Roadmap | `/api/roadmaps` |
