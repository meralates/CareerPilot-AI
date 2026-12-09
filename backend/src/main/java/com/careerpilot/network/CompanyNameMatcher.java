package com.careerpilot.network;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Şirket adlarını deterministik olarak normalleştirir ve karşılaştırır (AI yok). Küçük harf (Locale.ROOT),
 * aksan temizleme, noktalama temizleme ve yaygın hukuki ek ("inc", "ltd", "gmbh", "a.ş." ...) çıkarma uygulanır.
 *
 * <ul>
 *   <li>{@link Confidence#EXACT}: normalleştirilmiş adlar aynı.</li>
 *   <li>{@link Confidence#POSSIBLE}: kısa ad, uzun adın <b>baştan</b> kelime öbeği ve en az 4 karakterli
 *       ayırt edici bir kelime içeriyor (ör. "Acme" ↔ "Acme Cloud Services"). Kesin bağlantı olarak SUNULMAZ.</li>
 *   <li>{@link Confidence#NONE}: diğer her durum (ör. yalnızca "Global" gibi tek ortak kelime dahil değildir).</li>
 * </ul>
 */
public final class CompanyNameMatcher {

    public enum Confidence { EXACT, POSSIBLE, NONE }

    private static final Set<String> LEGAL_SUFFIXES = Set.of(
            "inc", "incorporated", "llc", "ltd", "limited", "gmbh", "corp", "corporation", "co", "company", "plc",
            "sa", "sas", "bv", "ag", "oy", "ab", "as", "asa", "sro", "srl", "spa", "pty", "lp", "llp",
            "anonim", "sirketi", "sti");

    private CompanyNameMatcher() {
    }

    public static String normalize(String name) {
        if (name == null) {
            return "";
        }
        String s = name.replace('İ', 'I').replace('ı', 'i').replace('ß', 's');
        s = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        s = s.toLowerCase(Locale.ROOT).replace("&", " and ").replaceAll("\\ba\\.\\s?s\\b\\.?", " as ");
        s = s.replaceAll("[^a-z0-9]+", " ").trim();
        List<String> tokens = Arrays.stream(s.split(" ")).filter(t -> !t.isEmpty()).toList();
        int end = tokens.size();
        while (end > 1 && LEGAL_SUFFIXES.contains(tokens.get(end - 1))) {
            end--;
        }
        return String.join(" ", tokens.subList(0, end));
    }

    public static Confidence compare(String a, String b) {
        String na = normalize(a);
        String nb = normalize(b);
        if (na.isEmpty() || nb.isEmpty()) {
            return Confidence.NONE;
        }
        if (na.equals(nb)) {
            return Confidence.EXACT;
        }
        String shorter = na.length() <= nb.length() ? na : nb;
        String longer = shorter == na ? nb : na;
        boolean tokenPrefix = (longer + " ").startsWith(shorter + " ");
        boolean distinctive = Arrays.stream(shorter.split(" ")).anyMatch(t -> t.length() >= 4);
        return tokenPrefix && distinctive ? Confidence.POSSIBLE : Confidence.NONE;
    }
}
