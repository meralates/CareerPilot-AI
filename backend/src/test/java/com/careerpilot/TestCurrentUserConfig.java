package com.careerpilot;

import com.careerpilot.common.CurrentUser;
import com.careerpilot.security.AppUser;
import com.careerpilot.security.AppUserRepository;
import com.careerpilot.security.AuthenticatedUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Test yerleşimi: istek gerçek bir {@link AuthenticatedUser} (JWT) ile geliyorsa o kullanıcı; aksi halde
 * ({@code @WithMockUser} / kimliksiz servis çağrısı) sabit bir varsayılan test kullanıcısı döner.
 * Böylece mevcut testler tek-kullanıcılı gibi çalışmaya devam eder, izolasyon testleri ise gerçek
 * kayıt/giriş akışını kullanır.
 */
@TestConfiguration
public class TestCurrentUserConfig {

    public static final String DEFAULT_EMAIL = "default-test-user@example.test";

    @Bean
    @Primary
    CurrentUser testCurrentUser(AppUserRepository users, com.careerpilot.network.CategoryRepository categories,
            org.springframework.context.ApplicationEventPublisher events) {
        return new CurrentUser() {
            @Override
            public Long id() {
                return resolve().id();
            }

            @Override
            public String email() {
                return resolve().email();
            }

            @Override
            public String fullName() {
                return resolve().fullName();
            }

            private AuthenticatedUser resolve() {
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                if (auth != null && auth.getPrincipal() instanceof AuthenticatedUser user) {
                    return user;
                }
                AppUser fallback = users.findByEmail(DEFAULT_EMAIL).orElseGet(() -> {
                    AppUser u = new AppUser();
                    u.setEmail(DEFAULT_EMAIL);
                    u.setFirstName("Default");
                    u.setLastName("Tester");
                    u.setPasswordHash("$2a$10$lmYNs6xsImaOvu1HMeYSMOHND5FIOluIdtlh9KIZrbTIdRzJprtiu");
                    return users.saveAndFlush(u);
                });
                if (categories.findAllByOwnerIdOrderByNameAsc(fallback.getId()).isEmpty()) {
                    events.publishEvent(new com.careerpilot.common.UserRegisteredEvent(fallback.getId()));
                }
                return new AuthenticatedUser(fallback.getId(), fallback.getEmail(), fallback.fullName(),
                        fallback.getPasswordHash());
            }
        };
    }
}
