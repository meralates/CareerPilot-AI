package com.careerpilot.security.tools;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * Bağımsız komut satırı aracı — {@code APP_AUTH_PASSWORD_HASH} için BCrypt özeti üretir.
 *
 * <p>Bilerek bir Spring bean/CommandLineRunner DEĞİLDİR: Spring context'i hiç başlatmaz, bu
 * yüzden Spring Boot/Maven'in process fork etme davranışına bağlı değildir ve şifre asla bir
 * komut satırı argümanı olarak verilmez (shell geçmişine veya {@code ps} çıktısına düşmez).
 * Şifre yalnızca stdin'den okunur — kullanım için {@code backend/scripts/set-password.sh}.
 */
public final class GeneratePasswordHash {

    private GeneratePasswordHash() {
    }

    public static void main(String[] args) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        String password = reader.readLine();

        if (password == null || password.isEmpty()) {
            System.err.println("Hata: stdin'den boş olmayan bir şifre bekleniyordu.");
            System.exit(1);
            return;
        }

        String hash = new BCryptPasswordEncoder().encode(password);
        System.out.println(hash);
    }
}
