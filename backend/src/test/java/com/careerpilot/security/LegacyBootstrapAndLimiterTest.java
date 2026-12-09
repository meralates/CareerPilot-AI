package com.careerpilot.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.careerpilot.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@IntegrationTest
class LegacyBootstrapAndLimiterTest {

    private static final String HASH = "$2a$10$lmYNs6xsImaOvu1HMeYSMOHND5FIOluIdtlh9KIZrbTIdRzJprtiu";

    @Autowired private AppUserRepository users;

    private AppUser legacy(String email) {
        AppUser u = new AppUser();
        u.setEmail(email);
        u.setFirstName("Legacy");
        u.setLastName("Owner");
        u.setPasswordHash(AppUser.UNSET_PASSWORD);
        return users.saveAndFlush(u);
    }

    @Test
    void passwordlessLegacyAccountReceivesTheOldHashOnceAndCannotLogInBefore() {
        AppUser legacy = legacy("legacy-owner@example.test");
        assertFalse(AuthenticatedUser.from(legacy).isEnabled());

        new LegacyUserBootstrap(users, HASH).run(null);

        AppUser reloaded = users.findById(legacy.getId()).orElseThrow();
        assertEquals(HASH, reloaded.getPasswordHash());
        assertTrue(AuthenticatedUser.from(reloaded).isEnabled());
    }

    @Test
    void bootstrapIsIdempotentAndIgnoresMissingOrInvalidHash() {
        AppUser legacy = legacy("legacy-two@example.test");
        new LegacyUserBootstrap(users, "").run(null);
        new LegacyUserBootstrap(users, "plain-text-not-a-hash").run(null);
        assertEquals(AppUser.UNSET_PASSWORD, users.findById(legacy.getId()).orElseThrow().getPasswordHash());

        new LegacyUserBootstrap(users, HASH).run(null);
        new LegacyUserBootstrap(users, "$2a$10$differentdifferentdifferentdifferentdifferentdifferentdiff").run(null);
        assertEquals(HASH, users.findById(legacy.getId()).orElseThrow().getPasswordHash());
    }

    @Test
    void limiterBlocksAfterConfiguredAttemptsPerKey() {
        LoginAttemptLimiter limiter = new LoginAttemptLimiter(3);
        assertTrue(limiter.tryAcquire("k"));
        assertTrue(limiter.tryAcquire("k"));
        assertTrue(limiter.tryAcquire("k"));
        assertFalse(limiter.tryAcquire("k"));
        assertTrue(limiter.tryAcquire("other"));
    }
}
