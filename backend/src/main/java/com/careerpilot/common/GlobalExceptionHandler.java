package com.careerpilot.common;

import jakarta.validation.ConstraintViolationException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex) {
        List<String> details = ex.getBindingResult().getFieldErrors().stream()
                .map(fieldError -> fieldError.getField() + ": " + fieldError.getDefaultMessage())
                .toList();
        // Alan bazlı, anlaşılır mesaj (genel "invalid fields" yerine): "url: The link is too long ...".
        String message = details.isEmpty() ? "Request body contains invalid fields" : String.join("; ", details);
        ApiError body = ApiError.of(HttpStatus.BAD_REQUEST.value(), "Validation Failed", message, details);
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiError> handleConstraintViolation(ConstraintViolationException ex) {
        ApiError body = ApiError.of(HttpStatus.BAD_REQUEST.value(), "Validation Failed", ex.getMessage());
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(UpstreamUnavailableException.class)
    public ResponseEntity<ApiError> handleUpstream(UpstreamUnavailableException ex) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(ApiError.of(HttpStatus.BAD_GATEWAY.value(), "Bad Gateway", ex.getMessage()));
    }

    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadable(org.springframework.http.converter.HttpMessageNotReadableException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiError.of(HttpStatus.BAD_REQUEST.value(), "Bad Request", "Malformed or incomplete request body"));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(ResourceNotFoundException ex) {
        ApiError body = ApiError.of(HttpStatus.NOT_FOUND.value(), "Not Found", ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    @ExceptionHandler(InvalidFileException.class)
    public ResponseEntity<ApiError> handleInvalidFile(InvalidFileException ex) {
        ApiError body = ApiError.of(HttpStatus.BAD_REQUEST.value(), "Invalid File", ex.getMessage());
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ApiError> handleConflict(ConflictException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiError.of(HttpStatus.CONFLICT.value(), "Conflict", ex.getMessage()));
    }

    @ExceptionHandler(com.careerpilot.job.fetch.JobPageUnreadableException.class)
    public ResponseEntity<ApiError> handleJobPageUnreadable(com.careerpilot.job.fetch.JobPageUnreadableException ex) {
        return ResponseEntity.status(422).body(ApiError.of(422, "Job page unreadable", ex.getMessage()));
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ApiError> handleBadRequest(BadRequestException ex) {
        ApiError body = ApiError.of(HttpStatus.BAD_REQUEST.value(), "Bad Request", ex.getMessage());
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiError> handleMaxUploadSizeExceeded(MaxUploadSizeExceededException ex) {
        ApiError body = ApiError.of(HttpStatus.BAD_REQUEST.value(), "Invalid File", "Uploaded file is too large");
        return ResponseEntity.badRequest().body(body);
    }

    /** Eşlenmemiş bir URL'e erişildiğinde Spring MVC'nin fırlattığı istisna — 404 olarak kalmalı. */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> handleNoResourceFound(NoResourceFoundException ex) {
        ApiError body = ApiError.of(HttpStatus.NOT_FOUND.value(), "Not Found", "No endpoint matches this request");
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    /** İzin verilmeyen bir HTTP metodu ile erişildiğinde (ör. desteklenmeyen {@code GET
     * /api/resumes/{id}}) Spring MVC'nin fırlattığı istisna — doğru yanıt 405'tir; bu handler
     * eklenmeden önce catch-all {@link #handleUnexpected} tarafından yakalanıp hatalı biçimde
     * 500 olarak dönüyordu (bkz. docs/CHALLENGES.md #23). */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiError> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        ApiError body = ApiError.of(HttpStatus.METHOD_NOT_ALLOWED.value(), "Method Not Allowed", ex.getMessage());
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(body);
    }

    /** Zorunlu sorgu parametresi eksik — istemci hatası (400), sunucu hatası (500) değil. */
    @ExceptionHandler(org.springframework.web.bind.MissingServletRequestParameterException.class)
    public ResponseEntity<ApiError> handleMissingParameter(
            org.springframework.web.bind.MissingServletRequestParameterException ex) {
        ApiError body = ApiError.of(HttpStatus.BAD_REQUEST.value(), "Bad Request",
                "Required parameter '" + ex.getParameterName() + "' is missing");
        return ResponseEntity.badRequest().body(body);
    }

    /** Sorgu/yol parametresi beklenen türde değil (ör. {@code resumeId=abc}) — 400. */
    @ExceptionHandler(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException ex) {
        ApiError body = ApiError.of(HttpStatus.BAD_REQUEST.value(), "Bad Request",
                "Parameter '" + ex.getName() + "' has an invalid value");
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception ex) {
        // Sunucu tarafında tam yığın izi loglanır; istemciye yalnızca genel bir mesaj döner
        // (iç detaylar veya kişisel veri asla yanıt gövdesine sızdırılmaz).
        log.error("Unhandled exception while processing request", ex);
        ApiError body = ApiError.of(HttpStatus.INTERNAL_SERVER_ERROR.value(), "Internal Server Error",
                "An unexpected error occurred");
        return ResponseEntity.internalServerError().body(body);
    }
}
