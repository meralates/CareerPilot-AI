package com.careerpilot.analysis;

import com.careerpilot.analysis.TechnologyCatalog.Entry;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * AI'nin ürettiği eşleşme durumlarını profil metnine karşı deterministik olarak sınırlar:
 * <ul>
 *   <li>Doğrudan deneyim kanıtı, yalnızca kullanıcının girdiği yetkinlik seviyesi ve ilişkili teknoloji kanıtı AYRI
 *       tutulur ({@link EvidenceBasis}); ilişkili teknoloji (React Native → React, RabbitMQ → Kafka, Docker →
 *       Kubernetes ...) en fazla PARTIAL olabilir.</li>
 *   <li>Zorunlu "N yıl" deneyim koşulları, kullanıcının kayıtlı profesyonel deneyim süresiyle karşılaştırılır.</li>
 *   <li>İlanda adı geçen ama AI'nin çıkarmadığı (ör. REST API) katalog teknolojileri gereksinim listesine eklenir.</li>
 * </ul>
 * Katalogda olmayan gereksinimlere dokunulmaz. Her değişiklik {@code notes}'a yazılır (kullanıcıya şeffaflık).
 */
public final class RequirementEvidenceGuard {

    private static final Pattern SKILL_LINE = Pattern.compile("^- (.+?)(?: \\[[^\\]]*\\])? — level (\\d)/5.*$");
    private static final int MAX_BACKSTOP = 5;

    private RequirementEvidenceGuard() {
    }

    /** Profil metninin "anlatı" (CV/deneyim/proje) ve "envanter" (öz değerlendirmeli yetkinlik) kısımları. */
    record Profile(String narrative, List<String> inventoryNames, List<Integer> inventoryLevels) {

        static Profile parse(String snapshot) {
            StringBuilder narrative = new StringBuilder();
            List<String> names = new ArrayList<>();
            List<Integer> levels = new ArrayList<>();
            boolean inInventory = false;
            for (String line : (snapshot == null ? "" : snapshot).split("\n")) {
                if (line.startsWith("Technical Skills (")) {
                    inInventory = true;
                    continue;
                }
                if (inInventory && line.isBlank()) {
                    inInventory = false;
                    continue;
                }
                if (inInventory) {
                    Matcher m = SKILL_LINE.matcher(line);
                    if (m.matches()) {
                        names.add(m.group(1));
                        levels.add(Integer.parseInt(m.group(2)));
                    } else {
                        names.add(line);
                        levels.add(0);
                    }
                    continue;
                }
                narrative.append(line).append('\n');
            }
            return new Profile(narrative.toString(), names, levels);
        }

        int inventoryLevel(Entry entry) {
            int best = -1;
            for (int i = 0; i < inventoryNames.size(); i++) {
                if (entry.matches(inventoryNames.get(i))) {
                    best = Math.max(best, inventoryLevels.get(i));
                }
            }
            return best;
        }
    }

    /** Katalog girdisinin profildeki kanıt türü ve (öz değerlendirme ise) seviyesi. */
    record Evidence(EvidenceBasis basis, int level, String relatedName) {
    }

    static Evidence evidenceFor(Entry entry, Profile profile) {
        if (entry.matches(profile.narrative())) {
            return new Evidence(EvidenceBasis.DIRECT, 5, null);
        }
        int level = profile.inventoryLevel(entry);
        if (level >= 1) {
            return new Evidence(EvidenceBasis.SELF_RATED, level, null);
        }
        for (String relatedId : entry.related()) {
            Optional<Entry> related = TechnologyCatalog.byId(relatedId);
            if (related.isPresent()
                    && (related.get().matches(profile.narrative()) || profile.inventoryLevel(related.get()) >= 1)) {
                return new Evidence(EvidenceBasis.RELATED, 0, related.get().display());
            }
        }
        return new Evidence(EvidenceBasis.NONE, 0, null);
    }

    /** Profilde (anlatı veya envanter) bu teknolojiye dair DOĞRUDAN bir kayıt var mı? CV iddialarını doğrulamak için. */
    public static boolean directlyEvidenced(Entry entry, String snapshot) {
        Profile profile = Profile.parse(snapshot);
        return entry.matches(profile.narrative()) || profile.inventoryLevel(entry) >= 1;
    }

    public static List<Requirement> apply(List<Requirement> requirements, JobAnalysis analysis, String snapshot,
            String jobText, Double professionalYears, List<String> notes) {
        return apply(requirements, analysis, snapshot, jobText, ExperienceFacts.ofYears(professionalYears), notes);
    }

    public static List<Requirement> apply(List<Requirement> requirements, JobAnalysis analysis, String snapshot,
            String jobText, ExperienceFacts experience, List<String> notes) {
        Profile profile = Profile.parse(snapshot);
        List<Requirement> result = new ArrayList<>(requirements);
        JobPostingContext.removeContextOnly(result, jobText, notes);
        for (Requirement r : result) {
            if (r.getCategory() == RequirementCategory.SKILL) {
                TechnologyCatalog.findForRequirementName(r.getName()).ifPresent(entry -> guardSkill(r, entry, profile, notes));
            } else if (r.getCategory() == RequirementCategory.EXPERIENCE) {
                guardExperience(r, jobText, experience, notes);
            }
        }
        addMissedMentions(result, analysis, profile, JobPostingContext.requirementText(jobText), notes);
        return result;
    }

    private static void guardSkill(Requirement r, Entry entry, Profile profile, List<String> notes) {
        Evidence evidence = evidenceFor(entry, profile);
        RequirementMatchStatus before = r.getMatchStatus();
        boolean claimed = before == RequirementMatchStatus.MET || before == RequirementMatchStatus.PARTIAL;
        RequirementMatchStatus after = before;
        String userEvidence = r.getUserEvidence();
        switch (evidence.basis()) {
            case DIRECT -> {
            }
            case SELF_RATED -> {
                if (evidence.level() < 3 && before == RequirementMatchStatus.MET) {
                    after = RequirementMatchStatus.PARTIAL;
                    userEvidence = "Only a self-rated level of " + evidence.level() + "/5 is recorded for " + entry.display()
                            + "; no CV, work or project text shows it in use.";
                }
            }
            case RELATED -> {
                if (before == RequirementMatchStatus.MET) {
                    after = RequirementMatchStatus.PARTIAL;
                }
                if (claimed) {
                    userEvidence = "Related experience only: " + evidence.relatedName() + " (not " + entry.display() + " itself).";
                }
            }
            case NONE -> {
                if (claimed) {
                    after = RequirementMatchStatus.MISSING;
                    userEvidence = null;
                }
            }
        }
        r.setEvidenceBasis(evidence.basis());
        if (after != before) {
            notes.add(entry.display() + " was changed from " + label(before) + " to " + label(after) + ": "
                    + (evidence.basis() == EvidenceBasis.RELATED
                            ? "only related experience (" + evidence.relatedName() + ") was found."
                            : evidence.basis() == EvidenceBasis.SELF_RATED
                                    ? "only a low self-rated level was found."
                                    : "no evidence for it was found in your profile."));
        }
        r.setMatchStatus(after);
        r.setUserEvidence(after == RequirementMatchStatus.MET || after == RequirementMatchStatus.PARTIAL ? userEvidence : null);
    }

    /** Deneyim süresi koşulları (yalnızca eşleşme durumunu etkileyen deneyim gereksinimlerinde). */
    static void guardExperience(Requirement r, String jobText, ExperienceFacts experience, List<String> notes) {
        ExperienceRange range = ExperienceRange.of(r.getName(), r.getRequirementText(), r.getMinimumLevel(),
                r.getSourceEvidence(), jobText);
        if (range == null) {
            return;
        }
        boolean internships = ExperienceFacts.internshipsAccepted(jobText);
        Double years = experience.years(internships);
        if (years == null) {
            return;
        }
        String basis = internships ? "internships included, as the posting allows" : "internships excluded";
        int required = range.minimum();
        RequirementMatchStatus before = r.getMatchStatus();
        if (required == 0) { // alt sınır 0 (veya yalnızca üst sınır): yeni mezun koşulu karşılar
            r.setMatchStatus(RequirementMatchStatus.MET);
            r.setUserEvidence("The posting sets no minimum number of years; recorded professional experience: about "
                    + format(years) + " years (" + basis + ").");
            r.setEvidenceBasis(EvidenceBasis.DIRECT);
            if (before != RequirementMatchStatus.MET) {
                notes.add("The experience requirement accepts " + (range.max() == null ? "no prior experience"
                        : "0 to " + range.max() + " years") + ", so it was changed from " + label(before) + " to Met.");
            }
            return;
        }
        if (r.getImportance() != RequirementImportance.MANDATORY) {
            return;
        }
        // Belirli bir alandaki süre şartı, genel deneyim süresinden ayrı değerlendirilir.
        List<Entry> domain = TechnologyCatalog.mentionedIn(String.join(" ", nullToEmpty(r.getName()),
                nullToEmpty(r.getSourceEvidence())));
        Double domainYears = domain.isEmpty() ? null : experience.yearsMentioning(domain, internships);
        double counted = domainYears == null ? years : domainYears;
        boolean enough = required <= counted + 1 && !(counted == 0 && before == RequirementMatchStatus.MET);
        if (enough) {
            return;
        }
        if (domainYears != null && years + 1 >= required && before != RequirementMatchStatus.MET) {
            return; // genel süre yeterli; AI zaten alan deneyimini tam saymamış
        }
        RequirementMatchStatus after = years < required / 2.0
                ? RequirementMatchStatus.MISSING : RequirementMatchStatus.PARTIAL;
        String recorded = "Recorded professional experience: about " + format(years) + " years (" + basis + ")"
                + (domainYears == null ? "" : ", of which about " + format(domainYears) + " in roles mentioning "
                        + String.join(", ", domain.stream().map(Entry::display).toList())) + ".";
        r.setMatchStatus(after);
        r.setUserEvidence(after == RequirementMatchStatus.PARTIAL ? recorded : null);
        r.setEvidenceBasis(after == RequirementMatchStatus.PARTIAL ? EvidenceBasis.DIRECT : EvidenceBasis.NONE);
        if (before != after) {
            notes.add("The " + required + "+ years experience requirement was changed from " + label(before) + " to "
                    + label(after) + ". " + recorded);
        }
    }

    /** İlandaki asgari yıl şartı; üst sınır asgari sayılmaz. Şart yoksa 0. */
    public static int requiredYears(Requirement r) {
        ExperienceRange range = ExperienceRange.of(r.getName(), r.getRequirementText(), r.getMinimumLevel(),
                r.getSourceEvidence(), null);
        return range == null ? 0 : range.minimum();
    }

    private static void addMissedMentions(List<Requirement> result, JobAnalysis analysis, Profile profile, String jobText,
            List<String> notes) {
        if (analysis == null || jobText == null || jobText.isBlank()) {
            return;
        }
        String known = result.stream().map(r -> String.join(" ", nullToEmpty(r.getName()), nullToEmpty(r.getRequirementText()),
                nullToEmpty(r.getSourceEvidence()))).reduce("", (a, b) -> a + " " + b);
        int added = 0;
        for (Entry entry : TechnologyCatalog.all()) {
            if (!entry.backstop() || added >= MAX_BACKSTOP || entry.matches(known)) {
                continue;
            }
            Matcher m = entry.pattern().matcher(jobText);
            if (!m.find()) {
                continue;
            }
            Evidence evidence = evidenceFor(entry, profile);
            Requirement sibling = alternativeSibling(result, jobText, m.start());
            Requirement extra = new Requirement();
            if (sibling != null) { // "Docker, Kubernetes and/or OpenShift": AI'nin atladığı alternatif gruba katılır
                String label = sibling.getAlternativeGroup() != null ? sibling.getAlternativeGroup()
                        : "alt-" + TechnologyCatalog.findForRequirementName(sibling.getName()).map(Entry::id).orElse("group");
                sibling.setAlternativeGroup(label);
                extra.setAlternativeGroup(label);
                extra.setImportance(sibling.getImportance());
                extra.setWeight(sibling.getWeight());
            }
            extra.setJobAnalysis(analysis);
            extra.setCategory(RequirementCategory.SKILL);
            extra.setName(entry.display());
            String snippet = snippet(jobText, m.start(), m.end());
            extra.setRequirementText("Mentioned in the posting: \"" + snippet + "\"");
            extra.setSourceEvidence(snippet);
            if (sibling == null) {
                extra.setImportance(RequirementImportance.UNSPECIFIED);
                extra.setWeight(new BigDecimal("1.00"));
            }
            extra.setEvidenceBasis(evidence.basis());
            switch (evidence.basis()) {
                case DIRECT -> {
                    extra.setMatchStatus(RequirementMatchStatus.MET);
                    extra.setUserEvidence("Found in your CV, work or project data.");
                }
                case SELF_RATED -> {
                    boolean strong = evidence.level() >= 3;
                    extra.setMatchStatus(strong ? RequirementMatchStatus.MET : RequirementMatchStatus.PARTIAL);
                    extra.setUserEvidence("Self-rated level " + evidence.level() + "/5 in your skills.");
                }
                case RELATED -> {
                    extra.setMatchStatus(RequirementMatchStatus.PARTIAL);
                    extra.setUserEvidence("Related experience only: " + evidence.relatedName() + ".");
                }
                case NONE -> extra.setMatchStatus(RequirementMatchStatus.MISSING);
            }
            result.add(extra);
            added++;
            notes.add(entry.display() + " is named in the posting but was not extracted by the AI; it was added"
                    + (sibling != null ? " as an alternative to " + sibling.getName() + "." : " as an unspecified requirement."));
        }
    }

    /** "X, Y and/or Z" / "X or Z" / "X/Z": eşleşmeden hemen önce "or" ya da "/" ile bağlanan, zaten çıkarılmış gereksinim. */
    private static Requirement alternativeSibling(List<Requirement> existing, String jobText, int matchStart) {
        String prefix = jobText.substring(Math.max(0, matchStart - 40), matchStart);
        if (!Pattern.compile("(?:\\bor|/)\\s*$", Pattern.CASE_INSENSITIVE).matcher(prefix).find()) {
            return null;
        }
        Requirement found = null;
        int foundAt = -1;
        for (Requirement r : existing) {
            Optional<Entry> e = TechnologyCatalog.findForRequirementName(r.getName());
            if (e.isEmpty()) {
                continue;
            }
            Matcher pm = e.get().pattern().matcher(prefix);
            while (pm.find()) {
                if (pm.start() > foundAt) {
                    foundAt = pm.start();
                    found = r;
                }
            }
        }
        return found;
    }

    private static String snippet(String text, int start, int end) {
        int from = Math.max(0, start - 50);
        int to = Math.min(text.length(), end + 50);
        return text.substring(from, to).replaceAll("\\s+", " ").trim();
    }

    private static String label(RequirementMatchStatus s) {
        return s.name().charAt(0) + s.name().substring(1).toLowerCase(Locale.ROOT);
    }

    private static String format(double years) {
        return years == Math.floor(years) ? String.valueOf((int) years) : String.format(Locale.ROOT, "%.1f", years);
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
