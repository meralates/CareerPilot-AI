# ADR-0002: PostgreSQL host portu ve Docker ağ subnet'i

**Tarih:** 2026-12-07

## Bağlam
Geliştirme makinesinde zaten çalışan bir Postgres.app kurulumu **port 5432**'yi kullanıyor (`lsof` ile doğrulandı). Ayrıca bu makinede, kullanıcının diğer projelerine ait **62 adet** Docker ağı mevcut; `docker compose up` ilk denemede `"all predefined address pools have been fully subnetted"` hatasıyla başarısız oldu.

## Karar
- Docker Compose'daki PostgreSQL container'ı **host tarafında 5433** portuna bağlanır (`5433:5432`); container içinde hâlâ standart 5432 kullanılır. Yerel Postgres.app kurulumuna **hiç dokunulmadı**.
- `docker-compose.yml`'de özel bir ağ tanımlandı: `10.89.42.0/24` subnet'i ile adlandırılmış `careerpilot-ai_default` ağı. Bu, Docker'ın tükenmiş varsayılan adres havuzundan otomatik ayırmayı atlar.
- Diğer projelerin Docker ağları **pruning yapılmadı** — kullanıcının talimatı diğer projelere müdahale edilmemesiydi; bu nedenle genel bir temizlik yerine kendi projemize özel bir subnet tanımlamak tercih edildi.

## Sonuçlar
- Yerel geliştirmede backend'e bağlanırken `DB_PORT=5433` kullanılmalı (bu, `application.yml`'deki varsayılan değerdir).
- Docker Compose içindeki backend servisi container-to-container iletişimde `DB_HOST=postgres`, `DB_PORT=5432` kullanır (compose dosyasında override edilmiştir) — host portu yalnızca dışarıdan erişim içindir.

## Güncelleme (2026-12-07, Sprint 1 kapanış güvenlik kontrolü)
İlk sürümde `docker-compose.yml`'deki `ports` eşlemeleri (`"8080:8080"` vb.) IP belirtmediği için Docker bunları varsayılan olarak **tüm ağ arayüzlerine** (`0.0.0.0`) bağlıyordu — yani aynı yerel ağdaki başka bir cihaz da erişebilirdi. NFR-01 ("yerel demo veya korumalı erişim") gereğiyle bu düzeltildi: her üç servis de artık `127.0.0.1:<port>:<container-port>` olarak tanımlanır, yalnızca bu makineden erişilebilir. `docker compose port <servis> <port>` ile doğrulandı.
