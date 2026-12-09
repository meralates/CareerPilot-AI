package com.careerpilot.security;

import com.careerpilot.common.CurrentUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class SecurityCurrentUser implements CurrentUser {

    private AuthenticatedUser principal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            return user;
        }
        throw new IllegalStateException("No authenticated user in the current request");
    }

    @Override
    public Long id() {
        return principal().id();
    }

    @Override
    public String email() {
        return principal().email();
    }

    @Override
    public String fullName() {
        return principal().fullName();
    }
}
