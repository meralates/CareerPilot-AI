package com.careerpilot.common;

/**
 * Oturum açmış kullanıcı. Tüm modüller sahiplik filtrelerini bu arayüz üzerinden uygular; böylece
 * {@code security} modülünün iç tiplerine bağımlılık oluşmaz. İstek kimliksizse {@link #id()} fırlatır.
 */
public interface CurrentUser {

    Long id();

    String email();

    String fullName();
}
