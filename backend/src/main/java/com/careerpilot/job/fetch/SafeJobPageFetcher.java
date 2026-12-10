package com.careerpilot.job.fetch;

import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Kullanıcının verdiği ilan bağlantısından, erişime AÇIK içeriği güvenli biçimde okur.
 *
 * <ul>
 *   <li>SSRF + DNS rebinding: URL ve her yönlendirme hedefi {@link UrlSafety} ile doğrulanır; bağlantı, DOĞRULANAN
 *       IP adreslerine yapılır ({@link PinnedHttpTransport}) — doğrulamadan sonra DNS yeniden çözümlenmez.
 *       Yönlendirmeler elle (en çok 3) izlenir.</li>
 *   <li>robots.txt (RFC 9309): her ana makine için okunur; bot adımıza yasaklı yol okunmaz. robots.txt 4xx ise
 *       serbest, 5xx/ulaşılamaz ise güvenli tarafta kalıp okunmaz.</li>
 *   <li>LinkedIn: yalnızca oturumla ve kullanım koşullarıyla erişilebilir; hiç istek atılmaz, metin yapıştırılması
 *       istenir.</li>
 *   <li>Zaman aşımı (bağlantı 5 sn, toplam 10 sn), 2 MB sınırı, yalnızca metin içerik türleri.</li>
 *   <li>Giriş duvarı/CAPTCHA/401/403/999 AŞILMAYA ÇALIŞILMAZ; kısa/duvar içerik asla ilan sayılmaz.</li>
 * </ul>
 */
@Component
public class SafeJobPageFetcher implements JobPageFetcher {

    static final int MAX_BYTES = 2 * 1024 * 1024;
    static final int MIN_TEXT_CHARS = 200;
    private static final int MAX_ROBOTS_BYTES = 512 * 1024;
    private static final int MAX_REDIRECTS = 3;
    private static final String AGENT_TOKEN = "CareerPilotAI-JobReader";
    private static final Pattern WALL = Pattern.compile(
            "sign in|log in|join now|authwall|captcha|verify you are human|enable javascript|access denied",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern CHARSET = Pattern.compile("charset=([\\w-]+)", Pattern.CASE_INSENSITIVE);

    private final UrlSafety.HostResolver resolver;
    private final PageTransport transport;

    public SafeJobPageFetcher() {
        this(InetAddress::getAllByName, new PinnedHttpTransport());
    }

    SafeJobPageFetcher(UrlSafety.HostResolver resolver, PageTransport transport) {
        this.resolver = resolver;
        this.transport = transport;
    }

    @Override
    public FetchedPage fetch(String url) {
        UrlSafety.Target current = validate(url);
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            requireRobotsAllowed(current);
            PageTransport.RawResponse response = send(current, MAX_BYTES);
            int status = response.status();
            if (status >= 300 && status < 400) {
                String location = response.headers().get("location");
                if (location == null || hop == MAX_REDIRECTS) {
                    throw unreadable("The link redirects too many times or without a destination.");
                }
                current = validate(current.uri().resolve(location).toString());
                continue;
            }
            return toPage(current.uri(), response);
        }
        throw unreadable("The link redirects too many times.");
    }

    /** Doğrulama + LinkedIn engeli; adresler burada bir kez çözümlenir ve bağlantıda aynen kullanılır. */
    private UrlSafety.Target validate(String url) {
        UrlSafety.Target target = UrlSafety.validateTarget(url, resolver);
        String host = target.uri().getHost().toLowerCase(Locale.ROOT);
        if (host.equals("linkedin.com") || host.endsWith(".linkedin.com")) {
            throw unreadable("LinkedIn restricts automated access to job postings. Please paste the job description "
                    + "below to continue.");
        }
        return target;
    }

    private void requireRobotsAllowed(UrlSafety.Target target) {
        URI uri = target.uri();
        PageTransport.RawResponse robots = null;
        try {
            UrlSafety.Target robotsTarget = new UrlSafety.Target(uri.resolve("/robots.txt"), target.addresses());
            for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
                robots = transport.get(robotsTarget.uri(), robotsTarget.addresses(), MAX_ROBOTS_BYTES);
                String location = robots.headers().get("location");
                if (robots.status() < 300 || robots.status() >= 400 || location == null) {
                    break;
                }
                robotsTarget = validate(robotsTarget.uri().resolve(location).toString()); // yeniden doğrula + sabitle
            }
        } catch (IOException ex) {
            throw unreadable("The site's robots.txt could not be checked, so the page was not read. Paste the job "
                    + "description text instead.");
        }
        int status = robots.status();
        if (status >= 400 && status < 500) {
            return; // robots.txt yok => kısıt yok (RFC 9309)
        }
        if (status < 200 || status >= 300) {
            throw unreadable("The site's robots.txt could not be checked (HTTP " + status + "), so the page was not "
                    + "read. Paste the job description text instead.");
        }
        String path = uri.getRawPath() == null || uri.getRawPath().isEmpty() ? "/" : uri.getRawPath();
        if (uri.getRawQuery() != null) {
            path += "?" + uri.getRawQuery();
        }
        String txt = new String(robots.body(), StandardCharsets.UTF_8);
        if (!RobotsRules.isAllowed(txt, AGENT_TOKEN, path)) {
            throw unreadable("This site's robots.txt does not allow automated reading of this page. Paste the job "
                    + "description text instead.");
        }
    }

    private PageTransport.RawResponse send(UrlSafety.Target target, int maxBytes) {
        try {
            return transport.get(target.uri(), target.addresses(), maxBytes);
        } catch (IOException ex) {
            throw unreadable("The job link could not be reached (network error or timeout).");
        }
    }

    private FetchedPage toPage(URI uri, PageTransport.RawResponse response) {
        int status = response.status();
        if (status < 200 || status >= 300) {
            String host = uri.getHost() == null ? "this site" : uri.getHost();
            throw unreadable("The site (" + host + ") did not allow reading this page (HTTP " + status
                    + "). Some sites require sign-in.");
        }
        String contentType = response.headers().getOrDefault("content-type", "").toLowerCase(Locale.ROOT);
        boolean html = contentType.contains("html");
        if (!html && !contentType.startsWith("text/plain")) {
            throw unreadable("The link does not point to a readable web page.");
        }
        String raw = new String(response.body(), charsetOf(contentType));
        String text = html ? HtmlText.extract(raw) : HtmlText.normalize(raw);
        if (text.length() < MIN_TEXT_CHARS || (text.length() < 1500 && WALL.matcher(text).find())) {
            throw unreadable("No readable job description was found at this link (it may require sign-in or load "
                    + "its content with JavaScript).");
        }
        return new FetchedPage(uri.toString(), text);
    }

    private Charset charsetOf(String contentType) {
        var matcher = CHARSET.matcher(contentType);
        if (matcher.find()) {
            try {
                return Charset.forName(matcher.group(1));
            } catch (RuntimeException ignored) {
                // geçersiz charset: UTF-8'e düş
            }
        }
        return StandardCharsets.UTF_8;
    }

    private JobPageUnreadableException unreadable(String message) {
        return new JobPageUnreadableException(message);
    }
}
