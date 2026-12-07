package com.careerpilot.security;

import com.careerpilot.common.ApiError;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/** Kimliği doğrulanmış ama yetkisi yetersiz bir istek için 403 Forbidden döner. */
@Component
public class JwtAccessDeniedHandler implements AccessDeniedHandler {

    // Normal MVC Jackson converter zincirinin dışında (filtre seviyesinde) çalıştığı için
    // kendi ObjectMapper'ını kullanır; uygulama genelindeki bean'e bağımlı değildir.
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException accessDeniedException)
            throws IOException {
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        ApiError body = ApiError.of(HttpStatus.FORBIDDEN.value(), "Forbidden",
                "You do not have sufficient permissions for this resource");
        objectMapper.writeValue(response.getWriter(), body);
    }
}
