package com.careerpilot.security;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerpilot.IntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** İki gerçek kullanıcı (kayıt + JWT ile) arasında veri izolasyonu: başkasının kaydı her zaman 404. */
@IntegrationTest
class MultiUserIsolationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    private String alice;
    private String bob;

    @BeforeEach
    void users() throws Exception {
        alice = register("alice@example.test");
        bob = register("bob@example.test");
    }

    private String register(String email) throws Exception {
        String res = mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"U\",\"lastName\":\"T\",\"email\":\"%s\",\"password\":\"Passw0rdOk\"}"
                                .formatted(email)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("token").asText();
    }

    private MockHttpServletRequestBuilder as(String token, MockHttpServletRequestBuilder b) {
        return b.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON);
    }

    private long create(String token, String url, String body) throws Exception {
        String res = mockMvc.perform(as(token, post(url)).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(res).get("id").asLong();
    }

    @Test
    void jobsAreInvisibleAndImmutableAcrossUsers() throws Exception {
        long jobId = create(alice, "/api/jobs", "{\"company\":\"Acme\",\"position\":\"Dev\",\"fullText\":\"text\"}");
        mockMvc.perform(as(bob, get("/api/jobs/" + jobId))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, put("/api/jobs/" + jobId))
                .content("{\"company\":\"X\",\"position\":\"Y\",\"fullText\":\"t\"}")).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, delete("/api/jobs/" + jobId))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, get("/api/jobs"))).andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)));
        mockMvc.perform(as(alice, get("/api/jobs"))).andExpect(jsonPath("$.items", hasSize(1)));
        mockMvc.perform(as(bob, get("/api/jobs/" + jobId + "/analysis"))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, post("/api/jobs/" + jobId + "/analysis"))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, get("/api/jobs/" + jobId + "/contacts"))).andExpect(status().isNotFound());
    }

    @Test
    void applicationsCannotBeCreatedOnOrReadFromAnotherUsersJob() throws Exception {
        long jobId = create(alice, "/api/jobs", "{\"company\":\"Acme\",\"position\":\"Dev\",\"fullText\":\"text\"}");
        long appId = create(alice, "/api/applications",
                "{\"jobPostingId\":%d,\"source\":\"LINKEDIN\",\"status\":\"APPLIED\"}".formatted(jobId));
        mockMvc.perform(as(bob, post("/api/applications"))
                .content("{\"jobPostingId\":%d,\"source\":\"LINKEDIN\",\"status\":\"APPLIED\"}".formatted(jobId)))
                .andExpect(status().isNotFound());
        mockMvc.perform(as(bob, get("/api/applications/" + appId))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, get("/api/applications"))).andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(as(bob, get("/api/applications?jobPostingId=" + jobId))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, delete("/api/applications/" + appId))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, get("/api/insights"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.funnel[0].count").value(0));
        mockMvc.perform(as(bob, get("/api/dashboard"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.overview.totalApplications").value(0));
    }

    @Test
    void contactsCategoriesInteractionsAndReferralsAreOwnerScoped() throws Exception {
        long contactId = create(alice, "/api/contacts", "{\"fullName\":\"Pat\",\"company\":\"Acme\",\"contactStatus\":\"NOT_CONTACTED\",\"referralStatus\":\"NOT_REQUESTED\"}");
        mockMvc.perform(as(bob, get("/api/contacts/" + contactId))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, get("/api/contacts"))).andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(as(bob, post("/api/contacts/" + contactId + "/interactions"))
                .content("{\"interactionDate\":\"2027-01-01\"}")).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, get("/api/contacts/" + contactId + "/interactions"))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, get("/api/contacts/" + contactId + "/referrals"))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, delete("/api/contacts/" + contactId))).andExpect(status().isNotFound());

        // Kategori: kullanıcıya özel; aynı ad iki kullanıcıda çakışmaz, başkasının kategorisi bağlanamaz.
        long catId = create(alice, "/api/categories", "{\"name\":\"Mentors\"}");
        create(bob, "/api/categories", "{\"name\":\"Mentors\"}");
        mockMvc.perform(as(bob, delete("/api/categories/" + catId))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, post("/api/contacts"))
                .content("{\"fullName\":\"Z\",\"contactStatus\":\"NOT_CONTACTED\",\"referralStatus\":\"NOT_REQUESTED\",\"categoryIds\":[%d]}".formatted(catId))).andExpect(status().isBadRequest());
    }

    @Test
    void profilesAreSeparateAndNewUsersGetDefaultCategories() throws Exception {
        mockMvc.perform(as(alice, put("/api/profile")).content("{\"fullName\":\"Alice A\",\"targetPosition\":\"CTO\"}"))
                .andExpect(status().isOk());
        JsonNode bobProfile = objectMapper.readTree(mockMvc.perform(as(bob, get("/api/profile")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        org.junit.jupiter.api.Assertions.assertNotEquals("Alice A", bobProfile.path("fullName").asText());
        org.junit.jupiter.api.Assertions.assertTrue(bobProfile.path("targetPosition").isNull()
                || bobProfile.path("targetPosition").asText().isEmpty());
        mockMvc.perform(as(bob, get("/api/categories"))).andExpect(jsonPath("$", hasSize(5)));
    }

    @Test
    void skillsAndCalendarEventsAreOwnerScoped() throws Exception {
        long skillId = create(alice, "/api/skills", "{\"name\":\"Rust\",\"category\":\"Language\",\"currentLevel\":3}");
        mockMvc.perform(as(bob, get("/api/skills"))).andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(as(bob, delete("/api/skills/" + skillId))).andExpect(status().isNotFound());
        long eventId = create(alice, "/api/calendar/events",
                "{\"title\":\"Private\",\"eventType\":\"PERSONAL\",\"date\":\"2027-03-01\"}");
        mockMvc.perform(as(bob, get("/api/calendar/events/" + eventId))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, delete("/api/calendar/events/" + eventId))).andExpect(status().isNotFound());
        mockMvc.perform(as(bob, get("/api/calendar").param("from", "2027-03-01").param("to", "2027-03-31")))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void tokenOfDeletedOrForgedSubjectIsRejected() throws Exception {
        mockMvc.perform(get("/api/profile").header("Authorization", "Bearer " + alice + "x"))
                .andExpect(status().isUnauthorized());
    }
}
