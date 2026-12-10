package com.careerpilot.analysis.opportunity;

import com.careerpilot.analysis.TechnologyCatalog;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * AI'nin önerdiği CV metinlerindeki desteksiz iddiaları deterministik yakalar. Yalnızca tek tek kelime yasaklamaz:
 * (1) şişirici niteleyiciler, (2) profilde olmayan kıdem/unvan, (3) profilde olmayan mimari iddialar (mikroservis vb.),
 * (4) profilde DOĞRUDAN kanıtı olmayan teknolojiler (React Native ≠ React). Bir terim profilde kendisi geçiyorsa serbesttir.
 */
final class CvClaimGuard {

    /** Kanıtsız şişirme yapan niteleyiciler. */
    private static final List<String> INFLATING_TERMS = List.of("high-scale", "large-scale", "highly scalable", "scalable",
            "enterprise-scale", "enterprise-grade", "enterprise", "proven track record", "extensive", "expert", "proficient",
            "world-class", "high-performance", "cutting-edge", "seasoned", "exceptional", "deep expertise", "industry-leading",
            "mission-critical", "best-in-class");

    /** Kıdem/unvan iddiaları. */
    private static final List<Pattern> TITLES = List.of(
            Pattern.compile("\\bsenior\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bprincipal\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\barchitect\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(?:tech(?:nical)?|team|engineering) lead\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\blead (?:engineer|developer)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(?:engineering )?manager\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bhead of\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bstaff engineer\\b", Pattern.CASE_INSENSITIVE));

    /** Mimari/iş türü iddiaları: yalnızca profilde geçiyorsa. */
    private static final List<String> WORK_CLAIMS = List.of("microservice", "micro-service", "cloud-native", "event-driven",
            "distributed system", "high availability", "high-availability");

    /** CV metnine mevcut verilerde olmayan görev/başarı katan fiiller (kök biçimi). */
    private static final List<String> RESPONSIBILITY_VERBS = List.of("led", "manag", "mentor", "architect", "spearhead",
            "owned", "deploy", "launch", "optimiz", "optimis", "improv", "reduc", "increas", "production");

    private static final Pattern PROFESSIONAL_CLAIM = Pattern.compile(
            "\\b(?:professional|commercial|industry|production)(?:[ -]level)?[ -](?:[\\w+#.]+ ){0,3}?experience\\b"
                    + "|\\bprofessionally\\b|\\bin production\\b|\\byears? of (?:[\\w+#.]+ ){0,3}?experience\\b");

    private static final Pattern JOB_CLAIM = Pattern.compile(
            "\\b(?:intern(?:ship)?|employed|worked (?:at|for|as)|job as|professional(?:ly)?)\\b");

    private CvClaimGuard() {
    }

    /** Verilen (küçük harfli) çalışma kayıtlarında bulunmayan bir görev/başarı fiili ekleniyor mu? */
    static boolean addsResponsibility(String suggested, String snapshotSquashed) {
        String text = suggested.toLowerCase(Locale.ROOT);
        return RESPONSIBILITY_VERBS.stream().anyMatch(stem ->
                Pattern.compile("(?<![a-z])" + stem).matcher(text).find() && !snapshotSquashed.contains(stem));
    }

    /**
     * Bilgi/proje deneyimini iş veya staj deneyimi gibi sunan ifade mi?
     *
     * @param professionalWork staj dışı çalışma kayıtları (küçük harf)
     * @param anyWork staj dahil tüm çalışma kayıtları (küçük harf)
     */
    static boolean overstatesWork(String suggested, String professionalWork, String anyWork, String snapshotSquashed) {
        String text = suggested.toLowerCase(Locale.ROOT);
        var technologies = TechnologyCatalog.mentionedIn(suggested);
        var professional = PROFESSIONAL_CLAIM.matcher(text);
        if (professional.find() && !snapshotSquashed.contains(professional.group())
                && (professionalWork.isBlank() || technologies.stream().anyMatch(e -> !e.matches(professionalWork)))) {
            return true;
        }
        return Pattern.compile("\\bintern(?:ship)?\\b").matcher(text).find()
                && (!anyWork.contains("intern") || technologies.stream().anyMatch(e -> !e.matches(anyWork)));
    }

    /** Bir portföy projesine ilişkin gerekçe, onu iş/staj deneyimi gibi mi anlatıyor? */
    static boolean describesAsJob(String reason) {
        return JOB_CLAIM.matcher(reason.toLowerCase(Locale.ROOT)).find();
    }

    /** {@code snapshotSquashed}: profil metni (küçük harf, boşlukları sadeleştirilmiş). */
    static boolean unsupported(String suggested, String snapshotSquashed) {
        if (suggested == null || suggested.isBlank()) {
            return false;
        }
        String text = suggested.toLowerCase(Locale.ROOT);
        for (String term : INFLATING_TERMS) {
            if (containsWord(text, term) && !snapshotSquashed.contains(term)) {
                return true;
            }
        }
        for (Pattern title : TITLES) {
            if (title.matcher(text).find() && !title.matcher(snapshotSquashed).find()) {
                return true;
            }
        }
        for (String claim : WORK_CLAIMS) {
            if (text.contains(claim) && !snapshotSquashed.contains(claim)) {
                return true;
            }
        }
        for (TechnologyCatalog.Entry entry : TechnologyCatalog.mentionedIn(suggested)) {
            if (!entry.matches(snapshotSquashed)) {
                return true;
            }
        }
        return false;
    }

    /** Yalnızca kıdem/unvan iddiası (değerlendirme metni ilan teknolojilerinden söz edebilir, ama kullanıcıya unvan atayamaz). */
    static boolean claimsUnheldTitle(String text, String snapshotSquashed) {
        for (Pattern title : TITLES) {
            if (title.matcher(text).find() && !title.matcher(snapshotSquashed).find()) {
                return true;
            }
        }
        return false;
    }

    /** İddiada geçen, ne ilan gereksinimi ne de profil kaydı olan katalog teknolojisi (yoksa null). */
    static String unknownTechnology(String text, String snapshotSquashed, java.util.Set<String> requirementEntryIds) {
        for (TechnologyCatalog.Entry entry : TechnologyCatalog.mentionedIn(text)) {
            if (!requirementEntryIds.contains(entry.id()) && !entry.matches(snapshotSquashed)) {
                return entry.display();
            }
        }
        return null;
    }

    private static boolean containsWord(String text, String term) {
        return Pattern.compile("(?<![a-z0-9])" + Pattern.quote(term) + "(?![a-z0-9])").matcher(text).find();
    }
}
