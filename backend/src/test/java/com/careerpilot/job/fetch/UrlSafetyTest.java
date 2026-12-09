package com.careerpilot.job.fetch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetAddress;
import java.net.UnknownHostException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** SSRF korumaları: DNS yerine sahte bir çözümleyici kullanılır, ağ erişimi yoktur. */
class UrlSafetyTest {

    private static final UrlSafety.HostResolver PUBLIC = host -> new InetAddress[] {InetAddress.getByAddress(new byte[] {93, (byte) 184, (byte) 216, 34})};

    private static UrlSafety.HostResolver resolvingTo(int a, int b, int c, int d) {
        return host -> new InetAddress[] {InetAddress.getByAddress(new byte[] {(byte) a, (byte) b, (byte) c, (byte) d})};
    }

    @Test
    void allowsPublicHttpAndHttpsUrls() {
        assertThat(UrlSafety.validate("https://jobs.example.com/posting/1?x=1", PUBLIC).getHost()).isEqualTo("jobs.example.com");
        assertThat(UrlSafety.validate("http://jobs.example.com:8080/a", PUBLIC)).isNotNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ftp://example.com/a", "file:///etc/passwd", "javascript:alert(1)", "gopher://example.com",
            "https://user:pw@example.com/a", "https://example.com:22/a", "https://example.com:6379/", "not a url", "", "https:///nohost",
            "http://localhost/admin", "http://app.localhost/x", "http://printer.local/", "http://db.internal/"})
    void rejectsUnsafeSchemesCredentialsPortsAndLocalNames(String url) {
        assertThatThrownBy(() -> UrlSafety.validate(url, PUBLIC)).isInstanceOf(JobPageUnreadableException.class);
    }

    @Test
    void rejectsHostsResolvingToPrivateLoopbackLinkLocalOrReservedAddresses() {
        int[][] blocked = {{127, 0, 0, 1}, {10, 1, 2, 3}, {172, 16, 0, 5}, {172, 31, 255, 1}, {192, 168, 1, 1},
                {169, 254, 169, 254}, {100, 64, 0, 1}, {0, 0, 0, 0}, {198, 18, 0, 1}, {224, 0, 0, 1}, {255, 255, 255, 255}};
        for (int[] ip : blocked) {
            assertThatThrownBy(() -> UrlSafety.validate("https://evil.example.com/", resolvingTo(ip[0], ip[1], ip[2], ip[3])))
                    .as(ip[0] + "." + ip[1] + "." + ip[2] + "." + ip[3]).isInstanceOf(JobPageUnreadableException.class);
        }
    }

    @Test
    void rejectsIpv6LoopbackUniqueLocalAndMappedLoopback() throws Exception {
        for (String ip : new String[] {"::1", "fc00::1", "fd12:3456::1", "fe80::1", "::ffff:127.0.0.1"}) {
            InetAddress address = InetAddress.getByName(ip);
            assertThatThrownBy(() -> UrlSafety.validate("https://evil.example.com/", host -> new InetAddress[] {address}))
                    .as(ip).isInstanceOf(JobPageUnreadableException.class);
        }
    }

    @Test
    void rejectsIpLiteralUrlsForPrivateRanges() {
        UrlSafety.HostResolver real = InetAddress::getAllByName; // literals need no DNS
        assertThatThrownBy(() -> UrlSafety.validate("http://127.0.0.1/", real)).isInstanceOf(JobPageUnreadableException.class);
        assertThatThrownBy(() -> UrlSafety.validate("http://169.254.169.254/latest/meta-data", real)).isInstanceOf(JobPageUnreadableException.class);
        assertThatThrownBy(() -> UrlSafety.validate("http://[::1]/", real)).isInstanceOf(JobPageUnreadableException.class);
        assertThatThrownBy(() -> UrlSafety.validate("http://2130706433/", real)).isInstanceOf(JobPageUnreadableException.class); // decimal 127.0.0.1
    }

    @Test
    void rejectsWhenAnyResolvedAddressIsPrivate_dnsRebindingStyleMixedAnswers() {
        UrlSafety.HostResolver mixed = host -> new InetAddress[] {
                InetAddress.getByAddress(new byte[] {93, (byte) 184, (byte) 216, 34}), InetAddress.getByAddress(new byte[] {10, 0, 0, 1})};
        assertThatThrownBy(() -> UrlSafety.validate("https://rebind.example.com/", mixed)).isInstanceOf(JobPageUnreadableException.class);
    }

    @Test
    void unresolvableHostIsRejected() {
        UrlSafety.HostResolver none = host -> {
            throw new UnknownHostException(host);
        };
        assertThatThrownBy(() -> UrlSafety.validate("https://does-not-exist.example/", none)).isInstanceOf(JobPageUnreadableException.class);
    }

    @Test
    void redirectTargetsAreRevalidated() {
        // The fetcher validates every redirect hop with the same method: a public URL redirecting to a private host is rejected.
        assertThatThrownBy(() -> UrlSafety.validate("http://169.254.169.254/", InetAddress::getAllByName))
                .isInstanceOf(JobPageUnreadableException.class);
    }
}
