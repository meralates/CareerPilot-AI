package com.careerpilot.security;

public record LoginResponse(String token, String tokenType, long expiresInSeconds) {
}
