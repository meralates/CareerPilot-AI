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

## Sprint 3C'de eklenen uç noktalar (AI CV Optimizer — FR-09, Interview Preparation — FR-10)

| Modül | Uç noktalar |
|---|---|
| **AI CV Optimizer** | `POST /api/jobs/{jobId}/cv-optimization?resumeId=&force=`, `GET /api/jobs/{jobId}/cv-optimization?resumeId=` |
| **AI Interview Preparation** | `POST /api/jobs/{jobId}/interview-preparation?force=`, `GET /api/jobs/{jobId}/interview-preparation` |

İkisi de `com.careerpilot.analysis.Preparation` üzerinde (`type` ile ayrılan) saklanır; önbellek/outdated/force-reanalysis deseni Sprint 3B'deki `job_analysis` ile birebir aynıdır.

### `POST /api/jobs/{jobId}/cv-optimization?resumeId={resumeId}`
Seçilen `Resume`'un (kullanıcının bu ilana göndermeyi planladığı Application CV) metnini, ilan metnini, doğrulanmış profil özetini (Education/WorkExperience/Skill/Project/Certificate/Language) ve — varsa — bu ilan için en son başarılı Job Analysis'in MISSING/PARTIAL gereksinimlerini AI'ye gönderir. AI yalnızca öneri üretir; **CV hiçbir zaman otomatik değiştirilmez**. Aynı ilan/CV metni/profil durumu/model/prompt sürümü için önceden başarılı bir sonuç varsa (ve `force=true` verilmemişse) AI tekrar çağrılmadan önbellekten döner.

Response `200`:
```json
{
  "id": 3, "jobPostingId": 5, "resumeId": 10, "status": "SUCCESS",
  "modelUsed": "...", "promptVersion": "v1", "outdated": false,
  "errorMessage": null, "inputTokens": 640, "outputTokens": 420, "createdAt": "2026-12-08T...",
  "recommendations": [
    { "category": "SKILL_TO_HIGHLIGHT", "title": "Highlight Kubernetes",
      "currentPhrasing": null, "suggestedPhrasing": "Operated Kubernetes clusters in production",
      "rationale": "The posting asks for container orchestration experience", "priority": "HIGH",
      "evidence": "Skill: Kubernetes — level 4/5" }
  ],
  "disclaimer": "These are advisory suggestions grounded in your verified profile data. Your CV is never changed automatically — review each suggestion and edit your own CV. This does not guarantee an ATS pass or an interview."
}
```

**Kanıtsız öneri asla gösterilmez (backend tarafında zorunlu kılınır):** `SKILL_TO_HIGHLIGHT`/`PROJECT_TO_HIGHLIGHT` — CV'de henüz yer almayan bir içerik öneren kategoriler — gerçek bir `evidence` (doğrulanmış profil/portföy verisinden alıntı) taşımadıkça tamamen elenir (AI talimata uymasa bile). Diğer kategoriler ya CV'den bir alıntı (`currentPhrasing`) ya da `evidence` taşımalıdır; ikisi de yoksa öneri elenir.

Hata durumları: `400` (seçilen CV'de henüz çıkarılmış metin yok), `404` (ilan veya CV bulunamadı), `503`/`429`/`504`/`502` (AI yapılandırma/hız sınırı/zaman aşımı/sağlayıcı-şema hataları).

### `GET /api/jobs/{jobId}/cv-optimization?resumeId={resumeId}`
Bu ilan + CV sürümü kombinasyonu için en son optimizasyonu döner. Güncel ilan metni + CV metni + profil durumu ile saklanan sonucun önbellek anahtarı karşılaştırılır; uyuşmuyorsa `outdated: true` işaretlenip öyle döner (yeniden AI çağrısı yapılmaz). Hiç çalıştırılmamışsa `404`.

### `POST /api/jobs/{jobId}/interview-preparation`
İlan metnini, doğrulanmış profil özetini ve — varsa — bu ilan için en son başarılı Job Analysis'in MISSING/PARTIAL gereksinimlerini kullanarak kişiselleştirilmiş, konu bazlı bir çalışma rehberi üretir (**soru bankası, cevap puanlama veya canlı mülakat simülasyonu değildir**). Önbellek/force deseni CV Optimizer ile aynıdır; CV seçimi gerektirmez (Master CV + profil, varsa bağlamsal olarak kullanılır).

Response `200`:
```json
{
  "id": 4, "jobPostingId": 5, "status": "SUCCESS",
  "modelUsed": "...", "promptVersion": "v1", "outdated": false,
  "errorMessage": null, "inputTokens": 520, "outputTokens": 380, "createdAt": "2026-12-08T...",
  "topics": [
    { "topic": "Kubernetes in production", "subtopics": ["Deployments", "Autoscaling"],
      "priority": "HIGH", "reason": "The posting requires container orchestration experience, which the profile only partially covers",
      "keyPoints": ["Explain rollout strategy", "Discuss resource limits"],
      "relevantProjects": ["CareerPilot AI"], "skillGap": "No production Kubernetes experience in profile" }
  ],
  "disclaimer": "This is a topic-based study guide grounded in your verified profile data, not a question bank, answer scoring, or a live interview simulation."
}
```

`relevantProjects` yalnızca doğrulanmış profil verisinde gerçekten var olan proje adlarını içerir — AI talimatla uydurmaması istenir, ancak kaynak liste (hangi projelerin gerçek olduğu) zaten yalnızca profil özetinden geldiği için uydurma riski Job Analysis'teki kadar kritik değildir (buradaki asıl backend-zorunlu kısıtlama CV Optimizer'daki `evidence` kuralıdır).

Hata durumları: `404` (ilan bulunamadı), `503`/`429`/`504`/`502` (aynı AI altyapı hataları).

### `GET /api/jobs/{jobId}/interview-preparation`
En son çalışma rehberini döner; outdated mantığı `GET /api/jobs/{jobId}/analysis` ile aynıdır. Hiç çalıştırılmamışsa `404`.

Toplam: **40 REST uç noktası** (36 + bu 4 yeni).

## Sprint 3D'de eklenen uç noktalar (Bulk Job Analysis — FR-06, AI Career Roadmap — FR-07)

| Modül | Uç noktalar |
|---|---|
| **Bulk Job Analysis** | `GET /api/bulk-job-analysis/candidates?search=&seniority=`, `POST /api/bulk-job-analysis` |
| **AI Career Roadmap** | `POST /api/roadmap?force=`, `GET /api/roadmap`, `PATCH /api/roadmap/tasks/{taskId}/status` |

### `GET /api/bulk-job-analysis/candidates`
Mevcut `GET /api/jobs` arama filtreleriyle (`search`, `seniority`) ilan listesini döner — her ilan için ayrıca `hasAnalysis`/`outdated` bayrakları eklenir (seçim ekranındaki "Not analyzed"/"Outdated" rozetleri için). **Hiçbir AI çağrısı yapmaz.**

### `POST /api/bulk-job-analysis`
Kullanıcının seçtiği ilan kimlikleri (`{"jobPostingIds": [1,2,3]}`, boş olamaz) üzerinden, **daha önce çalıştırılmış** `JobAnalysis`/`Requirement` sonuçlarını yeniden kullanarak deterministik bir özet üretir. **Hiçbir AI çağrısı yapmaz** — hiç analiz edilmemiş ilanlar sessizce "analiz edilmemiş" listesine eklenir, otomatik olarak analiz tetiklenmez.

Response `200`:
```json
{
  "selectedCount": 3, "analyzedCount": 2, "notAnalyzedCount": 1, "outdatedCount": 0, "coverageRate": 66.67,
  "notAnalyzedJobPostings": [ { "jobPostingId": 9, "company": "...", "position": "...", "seniority": null, "hasAnalysis": false, "outdated": false } ],
  "outdatedJobPostings": [],
  "importanceDistribution": { "mandatory": 4, "preferred": 2, "unspecified": 0 },
  "matchDistribution": { "met": 3, "partial": 1, "missing": 2, "unverified": 0 },
  "technologyFrequency": [
    { "name": "Java", "occurrenceCount": 2, "mandatoryCount": 2, "preferredCount": 0, "unspecifiedCount": 0,
      "metCount": 2, "partialCount": 0, "missingCount": 0, "unverifiedCount": 0 }
  ],
  "topSkillGaps": [
    { "name": "Kubernetes", "occurrenceCount": 1, "mandatoryCount": 0, "preferredCount": 1, "unspecifiedCount": 0,
      "metCount": 0, "partialCount": 0, "missingCount": 1, "unverifiedCount": 0 }
  ],
  "disclaimer": "This summary only reflects the job postings you selected..."
}
```

**Normalizasyon ve kapsam (FR-06):** `technologyFrequency`/`topSkillGaps`/dağılımlar yalnızca `SKILL`/`CERTIFICATION`/`SOFT_SKILL` kategorilerini kapsar (`TechnicalScoreCalculator.TECHNICAL_CATEGORIES` ile birebir aynı — EXPERIENCE/EDUCATION/LANGUAGE zaten FR-04'te ilan başına ayrı raporlanıyor). Teknoloji adları `TechnologyNormalizer` ile deterministik normalleştirilir (kırp + `Locale.ROOT` ile küçük harf + iç boşlukları tekille — eş anlamlı birleştirme, ör. "Postgres"≈"PostgreSQL", kasıtlı olarak yapılmaz). Aynı teknoloji bir ilan içinde birden fazla gereksinimde geçerse yalnızca en yüksek önem derecesine (MANDATORY > PREFERRED > UNSPECIFIED) sahip olan temsilci sayılır — "aynı teknoloji bir ilanda yalnızca bir kez sayılsın" kuralı. `topSkillGaps`, `missingCount + partialCount` değerine göre sıralanmış, en fazla 15 teknolojilik bir alt kümedir.

Hata durumları: `400` (boş `jobPostingIds` listesi).

### `POST /api/roadmap`
Hedef pozisyon (profilde zorunlu), doğrulanmış profil özeti (yetkinlik+seviye+portföy) ve — opsiyonel body alanı `{"jobPostingIds": [...]}` ile — bir Bulk Job Analysis özetini AI'ye göndererek sabit **6 aylık** bir gelişim planı üretir. `jobPostingIds` boş/omit edilebilir — toplu ilan analizi roadmap için zorunlu değildir. Aynı hedef/profil/seçim durumu için önceden başarılı bir sonuç varsa (ve `force=true` verilmemişse) AI tekrar çağrılmadan önbellekten döner.

Response `200`:
```json
{
  "id": 1, "targetRole": "Senior Backend Engineer", "horizonMonths": 6, "status": "SUCCESS",
  "modelUsed": "...", "promptVersion": "v1", "outdated": false, "errorMessage": null,
  "inputTokens": 800, "outputTokens": 600, "createdAt": "2026-12-08T...",
  "sourceJobPostingIds": [],
  "months": [
    { "monthIndex": 1, "objective": "Strengthen Kubernetes fundamentals",
      "prioritySkills": ["Kubernetes"], "technicalSubtopics": ["Deployments", "Services"],
      "suggestedPortfolioProjects": ["A small microservice with health checks"],
      "completionCriteria": ["Can explain rollout strategies"],
      "skillGapRationale": "Profile shows Kubernetes at a beginner level",
      "tasks": [
        { "id": 10, "monthIndex": 1, "description": "Deploy the Order Service project on a local Kubernetes cluster",
          "status": "PENDING", "relatedSkillName": "Kubernetes", "relatedProjectName": "Order Service", "dueDate": null }
      ],
      "completedTaskCount": 0, "totalTaskCount": 1 }
  ],
  "completedTaskCount": 0, "totalTaskCount": 7, "progressPercentage": 0.0,
  "disclaimer": "This is a self-directed study plan grounded in your verified profile data. Completing it does not count as professional work experience and does not guarantee being hired. Skill levels in your profile are only ever changed by you, never automatically."
}
```

**Veri modeli (FR-07):** Her ayın betimsel içeriği (`objective`/`prioritySkills`/`technicalSubtopics`/`suggestedPortfolioProjects`/`completionCriteria`/`skillGapRationale`) doğrulanmış JSON olarak `Roadmap.content`'te saklanır. "Practical tasks" ise ayrı, sahici `RoadmapTask` satırlarıdır — kullanıcı bunları `PATCH .../tasks/{taskId}/status` ile işaretleyebilsin diye. Bir görev, AI'nin önerdiği `relatedSkillName`/`relatedProjectName` **yalnızca** profildeki MEVCUT bir Skill/Project adıyla (büyük/küçük harf duyarsız) birebir eşleşirse ilgili kayda bağlanır — eşleşme yoksa `null` kalır, **asla yeni bir Skill/Project otomatik oluşturulmaz** (yetkinlik seviyeleri kullanıcı onayı olmadan hiçbir zaman değişmez). `progressPercentage` her zaman backend'de, güncel `RoadmapTask` satırlarından hesaplanır — hiçbir zaman saklanmaz.

Hata durumları: `400` (profilde hedef pozisyon yok), `503`/`429`/`504`/`502` (AI altyapı hataları).

### `GET /api/roadmap`
En son planı döner; outdated mantığı diğer AI özellikleriyle aynıdır (güncel hedef pozisyon + profil + — varsa — Bulk Job Analysis özeti yeniden hesaplanıp saklanan `cacheKey` ile karşılaştırılır). Hiç üretilmemişse `404`.

### `PATCH /api/roadmap/tasks/{taskId}/status`
Body: `{"status": "DONE"}` veya `{"status": "PENDING"}`. Güncellenen görevin ait olduğu tam `Roadmap` yanıtını (yeniden hesaplanmış `progressPercentage` ile) döner.

Toplam: **45 REST uç noktası** (40 + bu 5 yeni: 2 Bulk Job Analysis + 3 AI Career Roadmap).

## Sprint 4'te eklenen uç noktalar (Dashboard, Career Calendar, Application Insights)

Tümü JWT gerektirir (yetkisiz → 401). Hiçbiri AI çağrısı yapmaz; tüm hesaplar backend'de deterministiktir. Tarih/gün sınırları **Europe/Istanbul** (`app.time-zone`, `Clock` bean'i) içindir.

| Modül | Uç noktalar |
|---|---|
| **Dashboard** | `GET /api/dashboard` |
| **Career Calendar** | `GET /api/calendar?from=&to=&types=`, `GET /api/calendar/upcoming?limit=`, `GET/POST /api/calendar/events`, `GET/PUT/DELETE /api/calendar/events/{id}` |
| **Application Insights** | `GET /api/insights?from=&to=&status=&source=&targetRole=` |
| **Applications (değişen/yeni)** | `PATCH /api/applications/{id}/status` artık `responseSource` + `scheduledAt` kabul eder; yeni: `PATCH /api/applications/{id}/status-events/{eventId}/schedule` |

### `GET /api/dashboard`
Tek yanıt: `overview` (`totalApplications`, `activeApplications`, `upcomingInterviews`, `pendingFollowUps`, `learningProgress{inProgressGoals,tasksDone,tasksTotal,percent|null}`), `recentApplications` (en fazla 5, SAVED hariç), `upcomingDeadlines` (henüz başvurulmamış ilanlar, tarihe göre), `upcomingInterviews` (planlanmış, REJECTED/WITHDRAWN hariç, bugünün başından itibaren), `followUps` (tamamlanmamış, kişi başına en erken), `careerGoal`, `learningGoals` (IN_PROGRESS), `roadmap` (aktif roadmap görev ilerlemesi veya `null`), `recentAnalyses`. Boş veri → sıfırlar/boş listeler/`null` (uydurma değer yok). Roadmap yüzdesi `DONE görev / toplam görev`'dir, görev yoksa `null`.

### `GET /api/calendar`
`from`/`to` (YYYY-MM-DD, uçlar dahil, en fazla 366 gün; aksi 400). `types` isteğe bağlı virgüllü liste (`APPLICATION_DEADLINE, INTERVIEW, NETWORK_FOLLOW_UP, LEARNING_DEADLINE, PERSONAL`). Satır: `id` (kaynak-önekli, kararlı: `deadline-12`, `interview-34`, `followup-9`, `skill-3`, `task-7`, `manual-5`), `source` (`AUTOMATIC`|`MANUAL`), `type`, `title`, `date`, `time` (yoksa tüm gün), `description`, `completed` (başvurulmuş ilan / tamamlanmış takip / bitmiş öğrenme hedefi, aksi `null`), `link{type: JOB|CONTACT|LEARNING, id, label}`, `manualEventId`.
Otomatik kaynaklar: `job_posting.deadline`; `status_event.scheduled_at` (INTERVIEW); `interaction.follow_up_date`; `skill.target_date`; aktif roadmap'in `roadmap_task.due_date`'i.
`POST/PUT /api/calendar/events` gövdesi: `title` (zorunlu, ≤200), `eventType` (zorunlu), `date` (zorunlu), `time` (isteğe bağlı, `HH:mm`), `description`, `jobPostingId`, `contactId` (geçersiz kimlik → 400).

### `GET /api/insights`
`metrics` (`totalApplications`, `activeApplications`, `responseRate`/`interviewRate` = `{numerator, denominator, percentage|null, smallSample, sufficientData}` (payda 0 → percentage null; payda 1-2 → gerçek oran + smallSample=true), `offerCount`, `rejectionCount`, `averageResponseTime{days|null, sampleSize, smallSample, sufficientData}`), `granularity` (`WEEK`|`MONTH`), `applicationsOverTime`, `statusDistribution`, `sources`, `targetRoles` (ilk 10), `seniority` (veri yoksa boş), `funnel`, `filterOptions.targetRoles`, `minSampleSize` (=3). Hesap kuralları için bkz. `docs/sprint-reports/sprint-04.md` "Insights hesap tanımları".

### `PATCH /api/applications/{id}/status` (genişletildi)
Gövde: `status` (zorunlu), `notes`, `responseSource` (`USER_UPDATE` varsayılan | `COMPANY_RESPONSE` | `AUTO_ACKNOWLEDGEMENT`), `scheduledAt` (ISO-8601 an; **yalnızca INTERVIEW**, aksi 400). Yanıt: `firstResponseAt` artık yalnızca `COMPANY_RESPONSE` kayıtlarından türetilir; `interviewDates` artık planlanan (`scheduledAt`) mülakat zamanlarıdır; `statusHistory[]` her kayıtta `responseSource` + `scheduledAt` taşır.
`PATCH .../status-events/{eventId}/schedule` gövde `{scheduledAt|null}`: bir INTERVIEW kaydının planlanan zamanını ayarlar/temizler (başka durum → 400, başka başvurunun kaydı → 404).

Toplam: **45 + 8 = 53 REST uç noktası** (dashboard 1, calendar 7, insights 1, schedule 1 — `status` mevcut uç nokta genişletildi).

## Planlanan uç noktalar

Sprint 4 sonrası planlanan yeni modül uç noktası yoktur; kalan işler `docs/PROJECT_STATUS.md` "Bilinen gap'ler" bölümündedir.

## Sprint 5'te eklenen/değişen uç noktalar

| Metot | Yol | Açıklama |
|---|---|---|
| PUT | `/api/profile` | Ek alanlar: `email, phone, location, linkedinUrl, githubUrl, websiteUrl, professionalSummary` (URL'ler http(s) olmalı). Yanıt: `generatedSummary` (AI'sız, veriden üretilir), `hasPhoto` |
| GET / POST / DELETE | `/api/profile/photo` | Fotoğraf (yetkili). POST `multipart` `file`: yalnızca JPEG/PNG (içerik imzası doğrulanır), ≤ 2 MB; aksi 400 |
| POST | `/api/profile/export/cv` | Gövde: `{sections?, projectIds?, includePhoto?}`; yanıt `.docx` (tek sütun, ATS dostu). AI çağrısı yok; Master/Application CV'ye dokunmaz |
| POST | `/api/skills` , PUT `/api/skills/{id}` | Yalnızca envanter alanları (`name, category, currentLevel, notes`). Öğrenme alanları verilirse (eski format) kayıt öğrenme hedefi olur; PUT öğrenme hedefine dokunmaz |
| PUT / DELETE | `/api/skills/{id}/learning-goal` | Öğrenme hedefi oluştur/güncelle (`targetLevel, learningStatus, learningObjective, targetDate, resources`) / kaldır (yetkinlik ve seviyesi korunur) |
| POST | `/api/skills/import?preview=` | `targetLevel`/`learningStatus` artık opsiyonel. Yanıta `duplicates[]` eklendi (mevcut kayıt korunur, mevcut ve dosyadaki seviye/kategori gösterilir). `SkillResponse.learningGoalActive` eklendi |
| POST | `/api/resumes/{id}/parse` | CV parse çıktı bütçesi 4000 token; `finish_reason=length` açık hata mesajı verir; AI hatasında FAILED kaydı artık saklanır |

## Auth (Sprint 5, ADR-0006)
- `POST /api/auth/register` (herkese açık) `{firstName,lastName,email,password}` → 201 `{token,tokenType,expiresInSeconds,user}`; 409 e-posta zaten kayıtlı; 400 doğrulama (parola ≥ 8, harf + rakam).
- `POST /api/auth/login` `{email,password}` → 200 aynı yanıt; 401 `Incorrect email or password` (bilinmeyen e-posta ile yanlış parola aynı mesaj); 429 dakikada 10 deneme aşımı (`app.security.auth-attempts-per-minute`).
- `GET /api/auth/me` → oturumdaki kullanıcı. JWT subject = kullanıcı id'si.
- Tüm diğer uç noktalar yalnızca oturumdaki kullanıcının kayıtlarını görür; başkasının kaydı **404** döner (var olup olmadığı sızdırılmaz).

## Sprint 6'da eklenen uç noktalar (hepsi JWT korumalı; başkasının kaydı 404)

**Roadmap geçmişi/düzenleme (`/api/roadmaps`)** — `GET ?lifecycle=` · `GET /{id}` · `POST` (elle, AI yok) · `POST /generate?force=` · `POST /{id}/regenerate` (`confirmReplaceUntouched=true` zorunlu) · `PATCH /{id}` · `DELETE /{id}` · `POST /{id}/skills` · `DELETE /{id}/skills/{targetId}` · `POST /{id}/topics` · `PATCH|DELETE /topics/{id}` · `POST /{id}/tasks` · `PATCH|DELETE /tasks/{id}`. Eski `/api/roadmap` korunur.

**İlan içe aktarma (`/api/jobs/import`)** — `POST /smart/extract` (1 AI çağrısı, önizleme) · `POST /smart/save` (`analyze` bayrağı) · `GET /sample?format=csv|json` · `POST /preview` · `POST /commit` (otomatik analiz yok).

**Keşif (`/api/jobs/discovery`)** — `GET /status` · `GET /search?keyword&location&workMode` · `POST /save`.

**Analiz** — `GET /api/analysis/history` · `POST /api/analysis/run-selected` (≤10 ilan).

**Insights** — `GET /api/insights/skill-gap?role&seniority` · `POST /api/insights/skill-gap/learning-goal` · `GET /api/insights/rejections`. **Başvuru:** `PATCH /api/applications/{id}/feedback` (`rejectionReason`, `companyFeedback`; yalnızca REJECTED).

**Raporlar (`/api/reports`)** — `POST ?force=` (yalnızca kullanıcı isteğiyle AI) · `GET` · `GET /{id}` · `DELETE /{id}`.

Yeni hata eşlemeleri: `UpstreamUnavailableException` → 502; okunamayan istek gövdesi → 400.

## Sprint 7'de eklenen uç noktalar (Unified Opportunity Analysis, ADR-0008; JWT korumalı, başkasının kaydı 404)

**`/api/opportunities`**
- `POST /analyze` — gövde: `{ input?, force? }` (Final Quality: **tek alan**; bağlantı mı metin mi otomatik ayrılır, takip parametreleri temizlenir; eski `url`/`text` hâlâ kabul edilir). LinkedIn bağlantısı → **422** sabit mesaj, hiç istek atılmaz. Doğrulama hataları alan bazlı mesaj döner. (`force` Boolean). URL güvenle çekilir; okunamazsa **422** ve "metni yapıştır" mesajı (AI çağrılmaz, sonuç üretilmez). En az 150 karakter metin gerekir (12000'de kesilir). Master CV yoksa hata. Yanıt: ilan özeti, gereksinimler/uyumluluk (deterministik skor), CV stratejisi, proje önerileri, network zekâsı (EXACT/POSSIBLE), sonraki eylemler, `decision` (deterministik başvuru önceliği: STRONG_MATCH/CONSIDER_APPLYING/REVIEW_REQUIREMENTS/LOW_PRIORITY, zorunlu durum, güçlü yönler, endişeler), gereksinimlerde `alternativeGroup`/`evidenceBasis`/`coveredByAlternative`, `meta` (model, token, gecikme, `cached`, `saved`, `rulesOutdated`).
- `GET /{id}` — kayıtlı analizi yeniden açar.
- `POST /{id}/save` — taslağı Job Management'a taşır (`draft=false`); başvuru oluşturmaz.
- `POST /{id}/track` — yalnızca `SAVED` durumlu başvuru oluşturur (idempotent; asla `APPLIED`).

**`GET /api/insights/recommendations`** — AI'sız, deterministik: benzersiz ve güncel analizlerden öğrenme öncelikleri, sık istenen beceriler, sık karşılanmayan zorunlu gereksinimler, hedef roller. En az 3 güncel analiz yoksa öncelik üretilmez; seviyesi bilinmeyen beceri `null`.

`GET /api/dashboard` → `recentAnalyses[]` artık `saved` ve `outdated` alanlarını içerir. Yeni hata eşlemesi: `JobPageUnreadableException` → 422.

Final Release Fix: `GET /api/dashboard` → `recentAnalyses[]` fırsat (şirket+pozisyon+lokasyon) başına tek kayıt döner ve `earlierVersions` alanını içerir; tüm sürümler `GET /api/analysis/history`'dedir. `POST /api/opportunities/analyze` önbelleği prompt ve analiz kuralı sürümüne duyarlıdır.

## Final User Acceptance Fixes (JWT korumalı)

| Metot | Yol | Açıklama |
|---|---|---|
| GET / PUT | `/api/settings/ai` | `{analysisLanguage: ENGLISH\|TURKISH, analysisDetail: CONCISE\|DETAILED}`, kullanıcı bazlı |
| PUT | `/api/settings/password` | `{currentPassword, newPassword}`; yanlış mevcut parola **400**; hız sınırlı; başarıda yeni `AuthResponse` döner, eski tokenlar geçersiz olur |

Değişen yanıtlar: `GET /api/analysis/history` → `saved`, `opportunityKey`; `GET /api/bulk-job-analysis/candidates` → kaydedilmemiş analizli ilanlar da dahil, `saved`; `GET /api/applications` → `company`, `position`; skill gap `coverage.unsavedAnalyzedJobs`; kariyer raporu maddeleri `basis` (`JOB_DEMAND`/`PROFILE`).

`/api/jobs/import` ve `/api/jobs/discovery` uç noktaları korunur ancak arayüzden kullanılmaz.
