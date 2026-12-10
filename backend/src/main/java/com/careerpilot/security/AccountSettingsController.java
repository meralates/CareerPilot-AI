package com.careerpilot.security;

import com.careerpilot.common.AnalysisLanguage;
import com.careerpilot.common.ApiError;
import com.careerpilot.common.BadRequestException;
import com.careerpilot.common.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Oturumdaki kullanıcının hesap ayarları: parola değiştirme ve AI tercihleri. Parolalar asla loglanmaz. */
@RestController
@RequestMapping("/api/settings")
public class AccountSettingsController {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginAttemptLimiter limiter;
    private final CurrentUser currentUser;

    public AccountSettingsController(AppUserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService,
            LoginAttemptLimiter limiter, CurrentUser currentUser) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.limiter = limiter;
        this.currentUser = currentUser;
    }

    public record AiSettings(@NotNull AnalysisLanguage analysisLanguage, @NotNull AnalysisDetail analysisDetail) {
    }

    public record ChangePasswordRequest(
            @NotBlank @Size(max = 72) String currentPassword,
            @NotBlank
            @Size(min = 8, max = 72, message = "must be between 8 and 72 characters")
            @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "must contain at least one letter and one number")
            String newPassword) {

        @Override
        public String toString() {
            return "ChangePasswordRequest[redacted]";
        }
    }

    @GetMapping("/ai")
    public AiSettings ai() {
        AppUser user = me();
        return new AiSettings(user.getAnalysisLanguage(), user.getAnalysisDetail());
    }

    @PutMapping("/ai")
    @Transactional
    public AiSettings updateAi(@Valid @RequestBody AiSettings request) {
        AppUser user = me();
        user.setAnalysisLanguage(request.analysisLanguage());
        user.setAnalysisDetail(request.analysisDetail());
        users.save(user);
        return request;
    }

    /**
     * Mevcut parola doğrulanır. Başarıda daha önce verilmiş tüm token'lar geçersiz olur ve bu oturum için yeni token
     * döner. Yanlış parola 400 döner (401 arayüzde oturumu kapatırdı).
     */
    @PutMapping("/password")
    @Transactional
    public ResponseEntity<?> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        if (!limiter.tryAcquire("password|" + currentUser.id())) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(ApiError.of(429, "Too Many Requests", "Too many attempts. Please wait a minute and try again."));
        }
        AppUser user = me();
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Your current password is not correct.");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new BadRequestException("The new password must be different from the current one.");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setTokenVersion(user.getTokenVersion() + 1);
        users.save(user);
        return ResponseEntity.ok(new AuthResponse(
                jwtService.generateToken(String.valueOf(user.getId()), user.getTokenVersion()), "Bearer",
                jwtService.getExpirationSeconds(), AuthResponse.UserSummary.from(user)));
    }

    private AppUser me() {
        return users.findById(currentUser.id()).orElseThrow();
    }
}
