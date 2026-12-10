package com.careerpilot.security;

import com.careerpilot.common.ApiError;
import com.careerpilot.common.ConflictException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptLimiter limiter;
    private final SecurityCurrentUser currentUser;
    private final org.springframework.context.ApplicationEventPublisher events;

    public AuthController(AuthenticationManager authenticationManager, JwtService jwtService, AppUserRepository users,
            PasswordEncoder passwordEncoder, LoginAttemptLimiter limiter, SecurityCurrentUser currentUser,
            org.springframework.context.ApplicationEventPublisher events) {
        this.events = events;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.limiter = limiter;
        this.currentUser = currentUser;
    }

    @PostMapping("/register")
    @Transactional
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request, HttpServletRequest http) {
        String email = normalize(request.email());
        if (!limiter.tryAcquire("register|" + http.getRemoteAddr())) {
            return tooManyRequests();
        }
        if (users.existsByEmail(email)) {
            throw new ConflictException("An account with this email already exists");
        }
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setFirstName(request.firstName().strip());
        user.setLastName(request.lastName().strip());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        try {
            user = users.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            // Aynı anda gelen iki kayıt isteği: unique index kazananı belirler.
            throw new ConflictException("An account with this email already exists");
        }
        events.publishEvent(new com.careerpilot.common.UserRegisteredEvent(user.getId()));
        return ResponseEntity.status(HttpStatus.CREATED).body(tokenFor(user));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        String email = normalize(request.email());
        if (!limiter.tryAcquire("login|" + http.getRemoteAddr() + "|" + email)) {
            return tooManyRequests();
        }
        try {
            authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, request.password()));
        } catch (BadCredentialsException | DisabledException ex) {
            return unauthorized();
        } catch (AuthenticationException ex) {
            return unauthorized();
        }
        AppUser user = users.findByEmail(email).orElseThrow();
        return ResponseEntity.ok(tokenFor(user));
    }

    @GetMapping("/me")
    public AuthResponse.UserSummary me() {
        AppUser user = users.findById(currentUser.id()).orElseThrow();
        return AuthResponse.UserSummary.from(user);
    }

    private AuthResponse tokenFor(AppUser user) {
        return new AuthResponse(jwtService.generateToken(String.valueOf(user.getId()), user.getTokenVersion()), "Bearer",
                jwtService.getExpirationSeconds(), AuthResponse.UserSummary.from(user));
    }

    private static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private static ResponseEntity<ApiError> unauthorized() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiError.of(401, "Unauthorized", "Incorrect email or password"));
    }

    private static ResponseEntity<ApiError> tooManyRequests() {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .body(ApiError.of(429, "Too Many Requests", "Too many attempts. Please wait a minute and try again."));
    }
}
