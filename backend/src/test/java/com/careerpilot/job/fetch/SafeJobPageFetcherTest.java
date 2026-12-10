package com.careerpilot.job.fetch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** DNS pinning, robots.txt, yönlendirme ve LinkedIn davranışı — ağ yok, taşıma ve DNS sahte. */
class SafeJobPageFetcherTest {

    private static final InetAddress PUBLIC = addr(93, 184, 216, 34);
    private static final InetAddress LOOPBACK = addr(127, 0, 0, 1);
    private static final String JOB_HTML = "<html><body><h1>Senior .NET Engineer</h1><p>" + "We build order services with C# and ASP.NET Core. ".repeat(10)
            + "</p></body></html>";

    private static InetAddress addr(int a, int b, int c, int d) {
        try {
            return InetAddress.getByAddress(new byte[] {(byte) a, (byte) b, (byte) c, (byte) d});
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** İstek kaydeden sahte taşıma. */
    static class FakeTransport implements PageTransport {
        final List<String> requests = new ArrayList<>();
        final List<InetAddress> usedAddresses = new ArrayList<>();
        final java.util.function.Function<URI, RawResponse> handler;

        FakeTransport(java.util.function.Function<URI, RawResponse> handler) {
            this.handler = handler;
        }

        @Override
        public RawResponse get(URI uri, List<InetAddress> pinned, int maxBytes) throws IOException {
            requests.add(uri.toString());
            usedAddresses.addAll(pinned);
            return handler.apply(uri);
        }
    }

    private static PageTransport.RawResponse html(String body) {
        return new PageTransport.RawResponse(200, Map.of("content-type", "text/html; charset=utf-8"), body.getBytes(StandardCharsets.UTF_8));
    }

    private static PageTransport.RawResponse robots(String body) {
        return new PageTransport.RawResponse(200, Map.of("content-type", "text/plain"), body.getBytes(StandardCharsets.UTF_8));
    }

    private static PageTransport.RawResponse status(int code) {
        return new PageTransport.RawResponse(code, Map.of(), new byte[0]);
    }

    private static PageTransport.RawResponse redirect(String location) {
        return new PageTransport.RawResponse(302, Map.of("location", location), new byte[0]);
    }

    @Test
    void readsAllowedPageAndConnectsOnlyToTheValidatedAddress() {
        FakeTransport transport = new FakeTransport(uri -> uri.getPath().equals("/robots.txt") ? robots("User-agent: *\nDisallow: /admin") : html(JOB_HTML));
        SafeJobPageFetcher fetcher = new SafeJobPageFetcher(h -> new InetAddress[] {PUBLIC}, transport);

        JobPageFetcher.FetchedPage page = fetcher.fetch("https://jobs.example.com/posting/1");

        assertThat(page.text()).contains("Senior .NET Engineer").contains("ASP.NET Core");
        assertThat(transport.requests).containsExactly("https://jobs.example.com/robots.txt", "https://jobs.example.com/posting/1");
        assertThat(transport.usedAddresses).containsOnly(PUBLIC);
    }

    @Test
    void dnsRebindingCannotChangeTheConnectedAddress() {
        // 1. çözümleme genel IP, sonrakiler loopback döner (rebinding). Taşıma yalnızca doğrulanan IP'yi almalı.
        AtomicInteger lookups = new AtomicInteger();
        UrlSafety.HostResolver rebinding = h -> new InetAddress[] {lookups.getAndIncrement() == 0 ? PUBLIC : LOOPBACK};
        FakeTransport transport = new FakeTransport(uri -> uri.getPath().equals("/robots.txt") ? status(404) : html(JOB_HTML));

        new SafeJobPageFetcher(rebinding, transport).fetch("https://rebind.example.com/job");

        assertThat(lookups.get()).isEqualTo(1); // doğrulama sonrası ikinci DNS sorgusu yok
        assertThat(transport.usedAddresses).containsOnly(PUBLIC).doesNotContain(LOOPBACK);
    }

    @Test
    void redirectTargetIsRevalidatedAndPrivateTargetsAreRejected() {
        UrlSafety.HostResolver resolver = h -> new InetAddress[] {h.equals("internal-target.example.com") ? addr(10, 0, 0, 5) : PUBLIC};
        FakeTransport transport = new FakeTransport(uri -> uri.getPath().equals("/robots.txt") ? status(404) : redirect("https://internal-target.example.com/x"));

        assertThatThrownBy(() -> new SafeJobPageFetcher(resolver, transport).fetch("https://jobs.example.com/a"))
                .isInstanceOf(JobPageUnreadableException.class).hasMessageContaining("private or local");
        assertThat(transport.requests).noneMatch(r -> r.contains("internal-target"));
    }

    @Test
    void redirectToMetadataAddressLiteralIsRejected() {
        FakeTransport transport = new FakeTransport(uri -> uri.getPath().equals("/robots.txt") ? status(404) : redirect("http://169.254.169.254/latest/meta-data/"));
        assertThatThrownBy(() -> new SafeJobPageFetcher(h -> new InetAddress[] {h.equals("169.254.169.254") ? addr(169, 254, 169, 254) : PUBLIC}, transport)
                .fetch("https://jobs.example.com/a")).isInstanceOf(JobPageUnreadableException.class);
    }

    @Test
    void followsAValidRedirectAndChecksRobotsOnTheNewHost() {
        FakeTransport transport = new FakeTransport(uri -> {
            if (uri.getPath().equals("/robots.txt")) {
                return status(404);
            }
            return uri.getHost().equals("a.example.com") ? redirect("https://b.example.com/job") : html(JOB_HTML);
        });
        new SafeJobPageFetcher(h -> new InetAddress[] {PUBLIC}, transport).fetch("https://a.example.com/start");
        assertThat(transport.requests).contains("https://b.example.com/robots.txt", "https://b.example.com/job");
    }

    @Test
    void robotsDisallowStopsTheRequestWithoutFetchingThePage() {
        FakeTransport transport = new FakeTransport(uri -> uri.getPath().equals("/robots.txt") ? robots("User-agent: *\nDisallow: /jobs") : html(JOB_HTML));
        assertThatThrownBy(() -> new SafeJobPageFetcher(h -> new InetAddress[] {PUBLIC}, transport).fetch("https://jobs.example.com/jobs/1"))
                .isInstanceOf(JobPageUnreadableException.class).hasMessageContaining("robots.txt").hasMessageContaining("Paste the job description");
        assertThat(transport.requests).containsExactly("https://jobs.example.com/robots.txt");
    }

    @Test
    void robotsServerErrorOrUnreachableFailsClosed() {
        FakeTransport serverError = new FakeTransport(uri -> status(503));
        assertThatThrownBy(() -> new SafeJobPageFetcher(h -> new InetAddress[] {PUBLIC}, serverError).fetch("https://jobs.example.com/jobs/1"))
                .isInstanceOf(JobPageUnreadableException.class).hasMessageContaining("robots.txt");
        FakeTransport down = new FakeTransport(uri -> {
            throw new RuntimeException("not used");
        }) {
            @Override
            public RawResponse get(URI uri, List<InetAddress> pinned, int maxBytes) throws IOException {
                throw new IOException("timeout");
            }
        };
        assertThatThrownBy(() -> new SafeJobPageFetcher(h -> new InetAddress[] {PUBLIC}, down).fetch("https://jobs.example.com/jobs/1"))
                .isInstanceOf(JobPageUnreadableException.class);
    }

    @Test
    void linkedInIsNeverRequested() {
        FakeTransport transport = new FakeTransport(uri -> html(JOB_HTML));
        for (String url : new String[] {"https://www.linkedin.com/jobs/view/123", "https://linkedin.com/jobs/view/123", "https://de.linkedin.com/jobs/x"}) {
            assertThatThrownBy(() -> new SafeJobPageFetcher(h -> new InetAddress[] {PUBLIC}, transport).fetch(url))
                    .isInstanceOf(JobPageUnreadableException.class).hasMessageContaining("LinkedIn").hasMessageContaining("paste");
        }
        assertThat(transport.requests).isEmpty();
    }

    @Test
    void loginWallAndShortPagesAreNotTreatedAsJobPostings() {
        FakeTransport wall = new FakeTransport(uri -> uri.getPath().equals("/robots.txt") ? status(404)
                : html("<html><body><p>Please sign in to continue. " + "Join now. ".repeat(30) + "</p></body></html>"));
        assertThatThrownBy(() -> new SafeJobPageFetcher(h -> new InetAddress[] {PUBLIC}, wall).fetch("https://jobs.example.com/x"))
                .isInstanceOf(JobPageUnreadableException.class);
        FakeTransport forbidden = new FakeTransport(uri -> uri.getPath().equals("/robots.txt") ? status(404) : status(403));
        assertThatThrownBy(() -> new SafeJobPageFetcher(h -> new InetAddress[] {PUBLIC}, forbidden).fetch("https://jobs.example.com/x"))
                .isInstanceOf(JobPageUnreadableException.class).hasMessageContaining("HTTP 403");
    }
}
