package com.careerpilot.common;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerpilot.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Sprint 3E, docs/CHALLENGES.md #23: {@code GET /api/resumes/{id}} yolu yalnızca
 * {@code @DeleteMapping} ile tanımlı olduğu için Spring MVC bir
 * {@link org.springframework.web.HttpRequestMethodNotSupportedException} fırlatıyordu; bu istisna
 * için özel bir {@code @ExceptionHandler} eklenmeden önce son çare {@code Exception.class}
 * yakalayıcısı tarafından yakalanıp hatalı biçimde {@code 500}'e çevriliyordu.
 */
@IntegrationTest
@WithMockUser(roles = "USER")
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void getOnADeleteOnlyResumePathReturns405NotAGeneric500() throws Exception {
        mockMvc.perform(get("/api/resumes/1").with(user("admin").roles("USER")))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.error").value("Method Not Allowed"));
    }
}
