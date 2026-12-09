package com.careerpilot.common;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Uygulamanın "bugün" ve gün sınırı kavramı tek bir {@link Clock}'tan gelir (varsayılan
 * Europe/Istanbul). Takvim/Dashboard/Insights hesapları {@code LocalDate.now()} yerine bu bean'i
 * kullanır; böylece sunucu saat diliminden bağımsız olur ve testlerde sabitlenebilir.
 */
@Configuration
public class TimeConfig {

    @Bean
    public Clock clock(@Value("${app.time-zone:Europe/Istanbul}") String timeZone) {
        return Clock.system(ZoneId.of(timeZone));
    }
}
