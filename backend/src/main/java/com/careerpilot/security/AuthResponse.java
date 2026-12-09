package com.careerpilot.security;

public record AuthResponse(String token, String tokenType, long expiresInSeconds, UserSummary user) {

    public record UserSummary(Long id, String email, String firstName, String lastName) {
        static UserSummary from(AppUser user) {
            return new UserSummary(user.getId(), user.getEmail(), user.getFirstName(), user.getLastName());
        }
    }
}
