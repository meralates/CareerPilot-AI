package com.careerpilot.analysis.opportunity;

import com.careerpilot.analysis.opportunity.OpportunityDtos.AnalyzeRequest;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Dashboard'daki TEK giriş alanını çözümler: içerik bir bağlantı mı, ilan metni mi? Bağlantılarda yalnızca bilinen
 * takip (tracking) parametreleri ve parça (#fragment) temizlenir; ilanı tanımlayan parametreler (jobId, id ...) korunur.
 * Bu sınıf ağa çıkmaz; URL güvenliği (SSRF/DNS-rebinding/robots) {@code SafeJobPageFetcher}'dadır.
 */
final class SmartInput {

    /** @param url temizlenmiş bağlantı (yoksa null); @param text ilan metni (yoksa null). */
    record Resolved(String url, String text) {
    }

    static final String LINKEDIN_MESSAGE =
            "LinkedIn restricts automated access to job postings. Please paste the job description below to continue.";

    private static final Pattern SINGLE_URL = Pattern.compile("^(?:https?://|www\\.)\\S+$", Pattern.CASE_INSENSITIVE);
    private static final Set<String> TRACKING_PARAMS = Set.of("fbclid", "gclid", "msclkid", "dclid", "mc_cid", "mc_eid",
            "igshid", "ref", "refid", "referrer", "trk", "trkinfo", "trackingid", "tracking", "si", "_hsenc", "_hsmi",
            "li_fat_id", "lipi", "midtoken", "midsig", "originalsubdomain", "eid", "lever-source", "gh_src", "source_id",
            "mkt_tok", "vero_id", "yclid", "s_cid", "cmpid", "campaign", "campaignid");

    private SmartInput() {
    }

    static Resolved resolve(AnalyzeRequest request) {
        String input = blankToNull(request.input());
        String url = blankToNull(request.url());
        String text = blankToNull(request.text());
        if (input != null) { // tek alan: otomatik ayır
            if (isSingleUrl(input)) {
                return new Resolved(clean(input), null);
            }
            return new Resolved(null, input);
        }
        // Eski istemci biçimi: ayrı alanlar. url alanına yapıştırılan şey de temizlenir.
        return new Resolved(url == null ? null : clean(url), text);
    }

    static boolean isSingleUrl(String input) {
        return SINGLE_URL.matcher(input.trim()).matches();
    }

    static boolean isLinkedIn(String url) {
        if (url == null) {
            return false;
        }
        try {
            String host = new URI(url).getHost();
            if (host == null) {
                return false;
            }
            host = host.toLowerCase(Locale.ROOT);
            return host.equals("linkedin.com") || host.endsWith(".linkedin.com");
        } catch (URISyntaxException ex) {
            return url.toLowerCase(Locale.ROOT).contains("linkedin.com");
        }
    }

    /** Takip parametrelerini ve #fragment'ı kaldırır; şema yoksa https ekler. Ayrıştırılamazsa girdiyi aynen döndürür. */
    static String clean(String raw) {
        String trimmed = raw.trim();
        if (trimmed.toLowerCase(Locale.ROOT).startsWith("www.")) {
            trimmed = "https://" + trimmed;
        }
        try {
            URI uri = new URI(trimmed);
            String query = uri.getRawQuery();
            String kept = query == null ? null : Arrays.stream(query.split("&"))
                    .filter(p -> !p.isBlank() && !isTracking(p.contains("=") ? p.substring(0, p.indexOf('=')) : p))
                    .collect(Collectors.joining("&"));
            return new URI(uri.getScheme(), uri.getRawAuthority(), null, null, null).toString()
                    .concat(uri.getRawPath() == null ? "" : uri.getRawPath())
                    .concat(kept == null || kept.isEmpty() ? "" : "?" + kept);
        } catch (URISyntaxException | RuntimeException ex) {
            return trimmed;
        }
    }

    private static boolean isTracking(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        return n.startsWith("utm_") || TRACKING_PARAMS.contains(n);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
