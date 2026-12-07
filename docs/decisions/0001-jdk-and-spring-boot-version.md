# ADR-0001: JDK 21 + Spring Boot 4.0.10

**Tarih:** 2026-12-07

## Bağlam
Proje dokümanı "Java 21, Spring Boot" istiyor. Geliştirme makinesinde yalnızca JDK 24 kuruluydu. Ayrıca Spring Initializr (start.spring.io) bu tarihte **yalnızca Spring Boot ≥ 4.0.0** üretebiliyor — 3.x istenirse `"Invalid Spring Boot version... compatibility range is >=4.0.0"` hatası dönüyor; yani Spring Boot 3.x bu noktada fiilen desteklenmiyor.

## Karar
- **JDK 21**, `brew install openjdk@21` ile **keg-only** kuruldu (`/opt/homebrew/Cellar/openjdk@21/...`). Sistem varsayılanı (JDK 24) ve diğer projelerin Java yapılandırması **değiştirilmedi**. Yerel (Docker dışı) derleme/çalıştırma komutlarında `JAVA_HOME` bu proje özelinde elle verilir (bkz. README).
- **Spring Boot 4.0.10.RELEASE** (en eski stabil 4.x sürüm — en olgun seçenek) kullanıldı, `java.version=21` ile.
- Docker image'ları (`eclipse-temurin:21-jdk` / `-jre`) zaten izole olduğu için bu sorunu taşımaz.

## Sonuçlar / dikkat edilecekler
- Spring Boot 4, Spring Security 7 ve Spring Framework 7 ile geliyor; bazı API'ler 3.x'e göre değişti (örn. `DaoAuthenticationProvider` artık no-arg constructor sunmuyor, `UserDetailsService` constructor'a zorunlu; `AutoConfigureMockMvc` paket yolu `org.springframework.boot.webmvc.test.autoconfigure` oldu; test starter'lar `spring-boot-starter-*-test` olarak ayrıştırılmış durumda). Bu farklar Sprint 1 sırasında tespit edilip düzeltildi (bkz. `docs/CHALLENGES.md`).
- springdoc-openapi 2.8.6 ve jjwt 0.12.6, Boot 4 / Framework 7 ile sorunsuz çalıştığı doğrulandı (gerçek bağımlılık çözümü + çalışma zamanı testiyle).
- Yerel geliştirmede JDK 21'i PATH'e kalıcı olarak eklemedik (kullanıcının diğer projelerini etkilememek için); bu, her terminal oturumunda `JAVA_HOME` belirtme ihtiyacı doğurur — kabul edilebilir bir maliyet.
