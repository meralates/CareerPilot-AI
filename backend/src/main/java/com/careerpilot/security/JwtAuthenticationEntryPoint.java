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
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/**
 * Eksik veya geçersiz (hatalı imza, bozuk, süresi dolmuş) JWT için 401 Unauthorized döner.
 * Spring Security, anonim/doğrulanmamış bir principal reddedildiğinde bu entry point'i çağırır —
 * yetki (role) yetersizliği durumunda ise {@link JwtAccessDeniedHandler} (403) devreye girer.
 */
@Component
public class JwtAuthenticationEntryPoint implements AuthenticationEntryPoint {

    // Normal MVC Jackson converter zincirinin dışında (filtre seviyesinde) çalıştığı için
    // kendi ObjectMapper'ını kullanır; uygulama genelindeki bean'e bağımlı değildir.
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException authException)
            throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        ApiError body = ApiError.of(HttpStatus.UNAUTHORIZED.value(), "Unauthorized",
                "Missing or invalid authentication token");
        objectMapper.writeValue(response.getWriter(), body);
    }
}
