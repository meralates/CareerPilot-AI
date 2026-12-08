package com.careerpilot.ai;

import com.careerpilot.common.ApiError;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * AI istisnaları için ayrı bir {@code @RestControllerAdvice} — {@code common.GlobalExceptionHandler}
 * içine taşınmadı, çünkü bu {@code common}'ın {@code ai}'a bağımlı olmasına (modüller arası
 * bağımlılık yönünü tersine çeviren bir ilişkiye) yol açardı. {@code common.ApiError} yeniden
 * kullanılır; bu, her modülün zaten yaptığı tek yönlü bağımlılıktır.
 */
@RestControllerAdvice
public class AiExceptionHandler {

    @ExceptionHandler(AiNotConfiguredException.class)
    public ResponseEntity<ApiError> handleNotConfigured(AiNotConfiguredException ex) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ApiError.of(HttpStatus.SERVICE_UNAVAILABLE.value(), "AI Not Configured", ex.getMessage()));
    }

    @ExceptionHandler(AiRateLimitExceededException.class)
    public ResponseEntity<ApiError> handleRateLimit(AiRateLimitExceededException ex) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .body(ApiError.of(HttpStatus.TOO_MANY_REQUESTS.value(), "AI Rate Limit Exceeded", ex.getMessage()));
    }

    @ExceptionHandler(AiTimeoutException.class)
    public ResponseEntity<ApiError> handleTimeout(AiTimeoutException ex) {
        return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT)
                .body(ApiError.of(HttpStatus.GATEWAY_TIMEOUT.value(), "AI Request Timed Out", ex.getMessage()));
    }

    @ExceptionHandler(AiResponseValidationException.class)
    public ResponseEntity<ApiError> handleValidation(AiResponseValidationException ex) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(ApiError.of(HttpStatus.BAD_GATEWAY.value(), "AI Response Invalid", ex.getMessage()));
    }

    @ExceptionHandler(AiProviderException.class)
    public ResponseEntity<ApiError> handleProvider(AiProviderException ex) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(ApiError.of(HttpStatus.BAD_GATEWAY.value(), "AI Provider Error", ex.getMessage()));
    }
}
