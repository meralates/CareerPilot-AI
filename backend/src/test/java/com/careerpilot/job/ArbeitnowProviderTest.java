package com.careerpilot.job;

import static org.assertj.core.api.Assertions.assertThat;

import com.careerpilot.job.discovery.ArbeitnowProvider;
import com.careerpilot.job.discovery.JobDiscoveryProvider.DiscoveredJob;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Gerçek HTTP gövdesinin (Jackson 2/3 uyumu dahil) ayrıştırıldığını yerel sahte sunucuyla doğrular. */
class ArbeitnowProviderTest {

    @Test
    void parsesRealHttpResponse() throws Exception {
        String body = "{\"data\":[{\"slug\":\"s1\",\"company_name\":\"Foo\",\"title\":\"Dev\",\"location\":\"Berlin\","
                + "\"remote\":true,\"url\":\"https://x/y\",\"description\":\"<p>Hi</p>\",\"tags\":[\"Java\"],"
                + "\"job_types\":[\"full_time\"],\"created_at\":1700000000}]}";
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api", ex -> {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(200, bytes.length);
            ex.getResponseBody().write(bytes);
            ex.close();
        });
        server.start();
        try {
            List<DiscoveredJob> jobs = new ArbeitnowProvider("http://127.0.0.1:" + server.getAddress().getPort() + "/api").fetch();
            assertThat(jobs).hasSize(1);
            assertThat(jobs.get(0).company()).isEqualTo("Foo");
            assertThat(jobs.get(0).remote()).isTrue();
            assertThat(jobs.get(0).tags()).containsExactly("Java");
        } finally {
            server.stop(0);
        }
    }
}
