package com.careerpilot.security;

/**
 * Yalnızca testlerde kullanılan sabit kimlik bilgileri (src/test/resources/application.yml
 * ile eşleşir). Gerçek uygulama kimlik bilgileriyle hiçbir ilişkisi yoktur.
 */
final class TestAuthCredentials {

    static final String USERNAME = "testuser";
    static final String RAW_PASSWORD = "testpassword123";

    private TestAuthCredentials() {
    }
}
