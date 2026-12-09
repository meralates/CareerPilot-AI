package com.careerpilot.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tek seferlik devir (ADR-0006): V9 migration'ı mevcut veriyi sahipsiz bırakmamak için parolasız ("!")
 * bir legacy hesap oluşturur. Bu bileşen, eski {@code APP_AUTH_PASSWORD_HASH} ortam değişkenindeki
 * BCrypt özetini o hesaba AYNEN aktarır — kullanıcı mevcut parolasıyla girmeye devam eder, parola
 * yeniden üretilmez/görülmez. Hesap parolası zaten tanımlıysa hiçbir şey yapmaz (idempotent).
 */
@Component
public class LegacyUserBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LegacyUserBootstrap.class);

    private final AppUserRepository users;
    private final String legacyPasswordHash;

    public LegacyUserBootstrap(AppUserRepository users,
            @Value("${app.security.auth-password-hash:}") String legacyPasswordHash) {
        this.users = users;
        this.legacyPasswordHash = legacyPasswordHash;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        var pending = users.findByPasswordHash(AppUser.UNSET_PASSWORD);
        if (pending.isEmpty()) {
            return;
        }
        if (legacyPasswordHash == null || !legacyPasswordHash.startsWith("$2")) {
            log.warn("A migrated account has no password yet; set APP_AUTH_PASSWORD_HASH once to carry it over");
            return;
        }
        // Yalnızca ilk (en eski) legacy hesap devralınır.
        AppUser legacy = pending.stream().min(java.util.Comparator.comparing(AppUser::getId)).orElseThrow();
        legacy.setPasswordHash(legacyPasswordHash);
        log.info("Legacy account password carried over (user id {})", legacy.getId());
    }
}
