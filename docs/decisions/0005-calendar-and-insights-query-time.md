# ADR-0005: Calendar ve Insights için query-time aggregation

**Tarih:** 2026-12-07

## Bağlam
Onaylanan karar: Calendar için query-time aggregation, Application Insights için dinamik hesaplama kullanılacak (ayrı senkronize tablo yok).

## Karar
- `calendar_event` tablosu **yalnızca kullanıcının manuel eklediği** etkinlikleri tutar.
- Başvuru son tarihleri (`job_posting.deadline`), durum/mülakat tarihleri (`status_event`), network takip tarihleri (`interaction.follow_up_date`) ve öğrenme hedefleri (`roadmap_task.due_date`) **hiçbir yerde kopyalanmaz** — Calendar servisi (Sprint 2) bu kaynaklardan sorgu zamanında birleştirilmiş bir liste üretir.
- Application Insights'ın kendi tablosu yoktur; `application` + `status_event` üzerinden her istekte hesaplanır, `status <> 'SAVED'` filtresiyle.

## Gerekçe
- Senkronize bir "her şeyi tek tabloya kopyala" yaklaşımı, kaynak veride her güncelleme olduğunda tutarlılığı elle korumayı gerektirir — ekstra karmaşıklık ve hata riski (`gereksiz mühendislik karmaşıklığından kaçın` kuralına aykırı).
- Veri hacmi (tek kullanıcı, onlarca-yüzlerce kayıt) query-time join/aggregation için performans sorunu oluşturmayacak ölçektedir; ilgili FK sütunlarına eklenen index'ler (`idx_job_posting_deadline`, `idx_status_event_application_event_at`, `idx_interaction_follow_up_date`, `idx_roadmap_task_due_date`) bu sorguları destekler.

## Sonuçlar
- Calendar ve Insights modüllerinin servis katmanı (Sprint 2), ilgili repository'lerden salt-okunur sorgularla çalışacak; kendi entity'leri veya migration'ları olmayacak.
- Veri hacmi ileride önemli ölçüde artarsa (çok kullanıcılı sürüm gibi P1 ötesi bir senaryo), bu karar materialized view veya önbellekleme ile yeniden değerlendirilebilir — şu an için gerekli değildir.
