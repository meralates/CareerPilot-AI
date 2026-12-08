package com.careerpilot.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Bu Spring Boot/Jackson sürümünde otomatik yapılandırılan bir {@link ObjectMapper} bean'i
 * gelmiyor (MVC mesaj dönüştürücüleri kendi dahili örneğini kullanıyor) — bu yüzden JSON
 * tarihlerini ISO-8601 olarak yazan, uygulama genelinde enjekte edilebilen tek bir bean
 * burada tanımlanır (ör. güvenlik filtresi seviyesindeki hata yanıtları, testler).
 */
@Configuration
public class JacksonConfig {

    @Bean
    public ObjectMapper objectMapper() {
        return new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }
}
