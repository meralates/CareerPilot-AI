package com.careerpilot.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerpilot.IntegrationTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

/**
 * {@link ProfileSnapshotBuilder#build}'in, bir projeye birden fazla yetkinlik ilişkilendirildiğinde
 * bunları HER ZAMAN alfabetik sırayla yazdığını doğrular. {@code Project.relatedSkills} bir
 * {@code HashSet<Skill>}'tir ve {@code Skill} entity'si {@code equals}/{@code hashCode} override
 * etmez — bu yüzden ham (sıralanmamış) yineleme, farklı Hibernate oturumları arasında farklı bir
 * sırayla sonuçlanabilir. Bu metnin hash'i ({@code profileVersionHash}) `JobAnalysis`/
 * {@code Preparation}/{@code Roadmap}'in TÜMÜNÜN önbellek anahtarının bir parçası olduğu için,
 * sıralanmamış bir yineleme sahte "outdated" işaretlemelerine ve gereksiz yeniden analizlere yol
 * açardı (bkz. docs/CHALLENGES.md).
 */
@IntegrationTest
@WithMockUser(roles = "USER")
class ProfileSnapshotBuilderTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProfileSnapshotBuilder profileSnapshotBuilder;

    @Test
    void relatedSkillsOfAProjectAreAlwaysListedInAlphabeticalOrder() throws Exception {
        // Kasıtlı olarak alfabetik OLMAYAN bir ekleme sırasıyla oluşturulur — eğer kod ham
        // (sıralanmamış) Set yinelemesine dayansaydı, çıktı HashSet'in iç hash dağılımına bağlı
        // kalırdı; sıralama sayesinde çıktı her zaman "Ant, Mango, Zookeeper" olmalıdır. Kimlikler
        // sabit varsayılmaz (IDENTITY sekansları testler arasında geri alınmaz), POST
        // yanıtlarından okunur.
        long zookeeperId = createSkill("Zookeeper");
        long antId = createSkill("Ant");
        long mangoId = createSkill("Mango");

        mockMvc.perform(post("/api/projects")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("{ \"name\": \"Platform\", \"status\": \"IN_PROGRESS\", \"relatedSkillIds\": ["
                                + zookeeperId + "," + antId + "," + mangoId + "] }"))
                .andExpect(status().isCreated());

        String snapshot = profileSnapshotBuilder.build(null);

        assertThat(snapshot).contains("skills: Ant, Mango, Zookeeper");
    }

    private long createSkill(String name) throws Exception {
        String response = mockMvc.perform(post("/api/skills")
                        .with(user("admin").roles("USER"))
                        .contentType("application/json")
                        .content("{ \"name\": \"" + name + "\", \"currentLevel\": 2, \"targetLevel\": 4, "
                                + "\"learningStatus\": \"IN_PROGRESS\", \"resources\": [] }"))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }
}
