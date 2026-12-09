package com.careerpilot.job.fetch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

/** Gerçek soket: yerel sahte sunucu; taşıma doğrulama yapmaz (doğrulama UrlSafety'de), yalnızca verilen IP'ye bağlanır. */
class PinnedHttpTransportTest {

    private static ServerSocket serve(String response, AtomicReference<String> requestSeen) throws IOException {
        ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        Thread t = new Thread(() -> {
            try (Socket s = server.accept()) {
                byte[] buf = new byte[4096];
                int n = s.getInputStream().read(buf);
                requestSeen.set(new String(buf, 0, Math.max(n, 0), StandardCharsets.US_ASCII));
                OutputStream out = s.getOutputStream();
                out.write(response.getBytes(StandardCharsets.UTF_8));
                out.flush();
            } catch (IOException ignored) {
                // test sonlandı
            }
        });
        t.setDaemon(true);
        t.start();
        return server;
    }

    @Test
    void connectsToThePinnedAddressSendsHostHeaderAndReadsContentLengthBody() throws Exception {
        AtomicReference<String> seen = new AtomicReference<>();
        try (ServerSocket server = serve("HTTP/1.1 200 OK\r\nContent-Type: text/html\r\nContent-Length: 5\r\n\r\nhello", seen)) {
            URI uri = URI.create("http://jobs.example.test:" + server.getLocalPort() + "/p?x=1");
            // Ana makine adı çözümlenemez bir ad; bağlantı yalnızca verilen (sabitlenmiş) adrese gider.
            PageTransport.RawResponse r = new PinnedHttpTransport().get(uri, List.of(InetAddress.getLoopbackAddress()), 1000);
            assertThat(r.status()).isEqualTo(200);
            assertThat(new String(r.body(), StandardCharsets.UTF_8)).startsWith("hello");
            assertThat(r.headers()).containsEntry("content-type", "text/html");
            assertThat(seen.get()).startsWith("GET /p?x=1 HTTP/1.1").contains("Host: jobs.example.test:" + server.getLocalPort())
                    .contains("Accept-Encoding: identity").contains("User-Agent: CareerPilotAI-JobReader");
        }
    }

    @Test
    void decodesChunkedBodies() throws Exception {
        String body = "HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\nContent-Type: text/plain\r\n\r\n5\r\nhello\r\n6\r\n world\r\n0\r\n\r\n";
        try (ServerSocket server = serve(body, new AtomicReference<>())) {
            PageTransport.RawResponse r = new PinnedHttpTransport().get(URI.create("http://x.example.test:" + server.getLocalPort() + "/"),
                    List.of(InetAddress.getLoopbackAddress()), 1000);
            assertThat(new String(r.body(), StandardCharsets.UTF_8)).isEqualTo("hello world");
        }
    }

    @Test
    void capsTheBodyAtMaxBytes() throws Exception {
        String body = "HTTP/1.1 200 OK\r\nContent-Type: text/html\r\n\r\n" + "a".repeat(10_000);
        try (ServerSocket server = serve(body, new AtomicReference<>())) {
            PageTransport.RawResponse r = new PinnedHttpTransport().get(URI.create("http://x.example.test:" + server.getLocalPort() + "/"),
                    List.of(InetAddress.getLoopbackAddress()), 1_000);
            assertThat(r.body()).hasSize(1_000);
        }
    }

    @Test
    void doesNotFollowRedirectsAndRejectsGarbage() throws Exception {
        try (ServerSocket server = serve("HTTP/1.1 302 Found\r\nLocation: http://127.0.0.1/\r\n\r\n", new AtomicReference<>())) {
            PageTransport.RawResponse r = new PinnedHttpTransport().get(URI.create("http://x.example.test:" + server.getLocalPort() + "/"),
                    List.of(InetAddress.getLoopbackAddress()), 1000);
            assertThat(r.status()).isEqualTo(302);
            assertThat(r.headers()).containsEntry("location", "http://127.0.0.1/");
        }
        try (ServerSocket server = serve("not http at all\r\n\r\n", new AtomicReference<>())) {
            assertThatThrownBy(() -> new PinnedHttpTransport().get(URI.create("http://x.example.test:" + server.getLocalPort() + "/"),
                    List.of(InetAddress.getLoopbackAddress()), 1000)).isInstanceOf(IOException.class);
        }
    }
}
