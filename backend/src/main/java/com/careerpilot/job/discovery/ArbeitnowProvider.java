package com.careerpilot.job.discovery;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Arbeitnow'un herkese açık, anahtarsız iş ilanı API'si (GET /api/job-board-api). Yalnızca kullanıcı arama yaptığında
 * çağrılır; sonuçlar kaydedilmez, kaynak URL korunur. Adres {@code app.job-discovery.base-url} ile değiştirilebilir.
 */
@Component
public class ArbeitnowProvider implements JobDiscoveryProvider {

    private final RestClient client;
    private final ObjectMapper mapper = new ObjectMapper();

    public ArbeitnowProvider(@Value("${app.job-discovery.base-url:https://www.arbeitnow.com/api/job-board-api}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.client = RestClient.builder().requestFactory(factory).baseUrl(baseUrl)
                .defaultHeader("Accept", "application/json").build();
    }

    @Override
    public String name() {
        return "Arbeitnow";
    }

    @Override
    public List<DiscoveredJob> fetch() {
        JsonNode root;
        try {
            // Boot 4 MVC/RestClient Jackson 3 kullanır; bu sınıf Jackson 2 JsonNode ile çalıştığından gövde metin olarak okunur.
            root = mapper.readTree(client.get().retrieve().body(String.class));
        } catch (Exception ex) {
            throw new DiscoveryException("The job source is not reachable right now.", ex);
        }
        List<DiscoveredJob> jobs = new ArrayList<>();
        if (root == null || !root.has("data")) {
            return jobs;
        }
        for (JsonNode n : root.get("data")) {
            List<String> tags = new ArrayList<>();
            n.path("tags").forEach(t -> tags.add(t.asText()));
            List<String> types = new ArrayList<>();
            n.path("job_types").forEach(t -> types.add(t.asText()));
            String posted = n.has("created_at") && n.get("created_at").canConvertToLong()
                    ? Instant.ofEpochSecond(n.get("created_at").asLong()).toString() : null;
            jobs.add(new DiscoveredJob(n.path("slug").asText(null), n.path("company_name").asText(null),
                    n.path("title").asText(null), n.path("location").asText(null),
                    n.has("remote") ? n.get("remote").asBoolean() : null, types.isEmpty() ? null : types.get(0),
                    n.path("url").asText(null), stripHtml(n.path("description").asText("")), tags, posted));
        }
        return jobs;
    }

    static String stripHtml(String html) {
        return html.replaceAll("(?i)<br\\s*/?>|</p>|</li>", "\n").replaceAll("<[^>]+>", " ")
                .replace("&amp;", "&").replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">")
                .replaceAll("[ \\t]+", " ").replaceAll("\\n\\s*\\n+", "\n").trim();
    }
}
