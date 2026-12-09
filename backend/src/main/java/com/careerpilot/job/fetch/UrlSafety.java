package com.careerpilot.job.fetch;

import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.Set;

/**
 * SSRF koruması: yalnızca http/https, kullanıcı bilgisi içermeyen, izinli portlu ve çözümlenen TÜM adresleri
 * genel (public) olan URL'lere izin verir. Localhost, özel ağlar, link-local (bulut metadata 169.254.x),
 * CGNAT, benchmark ve çoklu yayın aralıkları reddedilir. Her yönlendirme adımında yeniden çağrılmalıdır.
 */
public final class UrlSafety {

    /** DNS çözümlemesi test edilebilirlik için enjekte edilir. */
    @FunctionalInterface
    public interface HostResolver {
        InetAddress[] resolve(String host) throws UnknownHostException;
    }

    private static final Set<Integer> ALLOWED_PORTS = Set.of(80, 443, 8080, 8443);

    private UrlSafety() {
    }

    /** Doğrulanmış URL + DOĞRULANAN adresler: bağlantı yalnızca bu adreslere yapılır (DNS pinning). */
    public record Target(URI uri, java.util.List<InetAddress> addresses) {
    }

    public static URI validate(String rawUrl, HostResolver resolver) {
        return validateTarget(rawUrl, resolver).uri();
    }

    public static Target validateTarget(String rawUrl, HostResolver resolver) {
        if (rawUrl == null || rawUrl.isBlank() || rawUrl.length() > 2000) {
            throw reject("The job link is empty or too long.");
        }
        URI uri;
        try {
            uri = new URI(rawUrl.trim());
        } catch (URISyntaxException ex) {
            throw reject("The job link is not a valid URL.");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw reject("Only http(s) job links are supported.");
        }
        if (uri.getUserInfo() != null) {
            throw reject("Links containing credentials are not supported.");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw reject("The job link has no host.");
        }
        int port = uri.getPort() == -1 ? (scheme.equals("https") ? 443 : 80) : uri.getPort();
        if (!ALLOWED_PORTS.contains(port)) {
            throw reject("This link uses a port that is not allowed.");
        }
        String lowerHost = host.toLowerCase(Locale.ROOT);
        if (lowerHost.equals("localhost") || lowerHost.endsWith(".localhost") || lowerHost.endsWith(".local")
                || lowerHost.endsWith(".internal")) {
            throw reject("Local or internal addresses are not allowed.");
        }
        InetAddress[] addresses;
        try {
            addresses = resolver.resolve(host);
        } catch (UnknownHostException ex) {
            throw reject("The host of this link could not be resolved.");
        }
        if (addresses == null || addresses.length == 0) {
            throw reject("The host of this link could not be resolved.");
        }
        for (InetAddress address : addresses) {
            if (isNonPublic(address)) {
                throw reject("This link points to a private or local network address, which is not allowed.");
            }
        }
        return new Target(uri, java.util.List.of(addresses));
    }

    static boolean isNonPublic(InetAddress a) {
        if (a.isAnyLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress() || a.isSiteLocalAddress()
                || a.isMulticastAddress()) {
            return true;
        }
        byte[] b = a.getAddress();
        if (b.length == 4) {
            int o1 = b[0] & 0xff;
            int o2 = b[1] & 0xff;
            return o1 == 0 // 0.0.0.0/8
                    || (o1 == 100 && o2 >= 64 && o2 <= 127) // CGNAT 100.64/10
                    || (o1 == 192 && o2 == 0 && (b[2] & 0xff) == 0) // 192.0.0.0/24
                    || (o1 == 198 && (o2 == 18 || o2 == 19)) // benchmarking 198.18/15
                    || o1 >= 240; // reserved + broadcast
        }
        // IPv6: ULA fc00::/7
        return (b[0] & 0xfe) == 0xfc;
    }

    private static JobPageUnreadableException reject(String message) {
        return new JobPageUnreadableException(message);
    }
}
