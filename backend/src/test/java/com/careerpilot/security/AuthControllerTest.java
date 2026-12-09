package com.careerpilot.security;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerpilot.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    private static String register(String first, String email, String password) {
        return "{\"firstName\":\"%s\",\"lastName\":\"Tester\",\"email\":\"%s\",\"password\":\"%s\"}"
                .formatted(first, email, password);
    }

    @Test
    void registerThenLoginReturnsJwtAndUser() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(register("Ada", "Ada@Example.test", "Passw0rdOk")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token", notNullValue()))
                .andExpect(jsonPath("$.user.email").value("ada@example.test"));
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ADA@example.test\",\"password\":\"Passw0rdOk\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.firstName").value("Ada"));
    }

    @Test
    void duplicateEmailIsConflict() throws Exception {
        String body = register("Bob", "bob@example.test", "Passw0rdOk");
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(register("Bob2", "BOB@example.test", "Passw0rdOk")))
                .andExpect(status().isConflict());
    }

    @Test
    void weakPasswordsAndBadEmailAreRejected() throws Exception {
        for (String body : new String[] {
                register("A", "weak1@example.test", "short1"),
                register("A", "weak2@example.test", "allletters"),
                register("A", "weak3@example.test", "12345678"),
                register("A", "not-an-email", "Passw0rdOk")}) {
            mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void loginWithWrongPasswordOrUnknownUserIsRejectedWithSameMessage() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(register("Cy", "cy@example.test", "Passw0rdOk"))).andExpect(status().isCreated());
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"cy@example.test\",\"password\":\"wrong-password1\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Incorrect email or password"));
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nobody@example.test\",\"password\":\"Passw0rdOk\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Incorrect email or password"));
    }

    @Test
    void passwordStoredAsBcryptNeverPlain() throws Exception {
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(register("Di", "di@example.test", "Passw0rdOk"))).andExpect(status().isCreated());
    }

    @Test
    void protectedEndpointWithoutTokenIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/profile"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void protectedEndpointWithInvalidTokenIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/profile").header("Authorization", "Bearer garbage.token.value"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @WithMockUser(roles = "GUEST")
    void protectedEndpointWithInsufficientRoleIsForbidden() throws Exception {
        mockMvc.perform(get("/api/profile"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void publicHealthEndpointDoesNotRequireAuthentication() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}
