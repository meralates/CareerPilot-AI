package com.careerpilot.security;

import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/** Güvenlik bağlamındaki asıl (principal): kullanıcı kimliği JWT subject'inden gelir. */
public record AuthenticatedUser(Long id, String email, String fullName, String passwordHash) implements UserDetails {

    static AuthenticatedUser from(AppUser user) {
        return new AuthenticatedUser(user.getId(), user.getEmail(), user.fullName(), user.getPasswordHash());
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_USER"));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isEnabled() {
        // "!" = parolası henüz devredilmemiş hesap: hiçbir parola ile giriş yapılamaz.
        return !AppUser.UNSET_PASSWORD.equals(passwordHash);
    }
}
