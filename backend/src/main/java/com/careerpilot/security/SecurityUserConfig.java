package com.careerpilot.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

/**
 * Tek kullanıcılı authentication (registration/OAuth/forgot-password kapsam dışı).
 * Kullanıcı adı ve BCrypt şifre özeti ortam değişkenlerinden okunur; kaynak kodda
 * veya veritabanında hiçbir açık/şifrelenmemiş kimlik bilgisi tutulmaz.
 */
@Configuration
public class SecurityUserConfig {

    @Bean
    public UserDetailsService userDetailsService(
            @Value("${app.security.auth-username}") String username,
            @Value("${app.security.auth-password-hash}") String passwordHash) {
        if (username == null || username.isBlank() || passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalStateException(
                    "APP_AUTH_USERNAME and APP_AUTH_PASSWORD_HASH environment variables must be set");
        }
        return new InMemoryUserDetailsManager(
                User.withUsername(username)
                        .password(passwordHash)
                        .roles("USER")
                        .build());
    }
}
