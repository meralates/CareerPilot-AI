package com.careerpilot.analysis;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * İlan metninin gereksinim/sorumluluk bağlamını, şirket tanıtımı, çalışan avantajları, eğitim/sertifika fırsatları ve
 * yasal metinden ayırır. Örn. "company paid Professional Certificates (Google Cloud Platform ...)" bir şart değildir.
 * Deterministik ve temkinlidir: yalnızca tanınan bölüm başlıkları ve açık ifade kalıpları dışarıda bırakılır.
 */
public final class JobPostingContext {

    private static final int FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    private static final Pattern OTHER_HEADING = Pattern.compile("^\\W*(?:(?:our\\s+)?(?:benefits(?:\\s*(?:and|&)\\s*perks)?"
            + "|perks(?:\\s*(?:and|&)\\s*benefits)?)|what\\s+we\\s+offer|what\\s+you(?:'|’)?ll\\s+get|we\\s+offer|why\\s+join(?:\\s+us)?"
            + "|why\\s+[\\p{L}0-9.&' -]{2,40}\\?|what(?:'s|’s|\\s+is)\\s+in\\s+it\\s+for\\s+you|about\\s+us|about\\s+the\\s+company"
            + "|about\\s+(?!the\\b|this\\b|you\\b|your\\b)[\\p{L}0-9.&-]+(?:\\s+[\\p{L}0-9.&-]+)?|who\\s+we\\s+are"
            + "|our\\s+(?:company|culture|story)|company\\s+(?:overview|profile)|yan\\s+haklar|sunduklarımız|(?:size\\s+)?neler\\s+sunuyoruz"
            + "|hakkımızda|biz\\s+kimiz|iş\\s+ilanınızda\\s+bulunan\\s+haklar)\\s*[:?!]*\\s*$", FLAGS);

    private static final Pattern INLINE_OTHER_HEADING = Pattern.compile(
            "^\\W*(?:benefits|perks|what we offer|we offer|yan haklar)\\s*:", FLAGS);

    private static final String ROLE_HEADINGS = "(?:(?:key|main|job|your|minimum|basic|required|preferred|general)\\s+)?"
            + "(?:requirements|qualifications|responsibilities|duties|skills(?:\\s+(?:and|&)\\s+experience)?|technical\\s+skills"
            + "|tech\\s+stack|what\\s+you(?:'|’)?ll\\s+(?:do|bring)|what\\s+we(?:'re|’re|\\s+are)\\s+looking\\s+for|who\\s+you\\s+are"
            + "|about\\s+(?:the|this)\\s+(?:role|job|position)|about\\s+you|the\\s+role|job\\s+description|must[-\\s]haves?"
            + "|nice[-\\s]to[-\\s]haves?|aranan\\s+nitelikler|genel\\s+nitelikler|nitelikler|iş\\s+tanımı|sorumluluklar|gereksinimler)";

    // Başlık kendi satırında, "Requirements: ..." biçiminde ya da önceki cümleye yapışık ("practices.Key Responsibilities") olabilir.
    private static final Pattern ROLE_HEADING = Pattern.compile(
            "(?:^\\W*" + ROLE_HEADINGS + "\\s*(?:[:?!].*)?$)|(?:[.!?]\\s*" + ROLE_HEADINGS + "\\s*:?\\s*$)", FLAGS);

    private static final Pattern NON_REQUIREMENT_SENTENCE = Pattern.compile("company[-\\s](?:paid|sponsored|funded)"
            + "|(?:paid|sponsored)\\s+(?:professional\\s+)?certifi|certification\\s+(?:opportunit|budget|support|program|reimburse)"
            + "|opportunit(?:y|ies)\\s+to\\s+(?:get|obtain|earn|gain)\\b.{0,60}certifi|online\\s+(?:training|learning)\\s+platforms?"
            + "|(?:training|learning|education)\\s+(?:budget|allowance|stipend|opportunit)|learning\\s*(?:&|and)\\s*development\\s+opportunit"
            + "|\\bwe\\s+offer\\b|health\\s+insurance|meal\\s+(?:card|voucher)|sertifika\\s+(?:imk[aâ]n|fırsat|destek)"
            + "|eğitim\\s+(?:imk[aâ]n|fırsat|destek|bütçe)|kişisel\\s+veri"
            + "|\\b(?:is|are)\\s+an?\\s+[^.]{0,100}?\\b(?:company|firm|consultancy|provider|vendor)\\b", FLAGS);

    private static final Pattern SENTENCE_BREAK = Pattern.compile("(?<=[\\p{L}\\d)][.!?])(?=\\s|\\p{Lu}\\p{Ll})");

    private JobPostingContext() {
    }

    /** İlan metni; gereksinim sayılmayan kısımlar boşlukla maskelenir (uzunluk ve konumlar korunur). */
    public static String requirementText(String jobText) {
        if (jobText == null || jobText.isEmpty()) {
            return "";
        }
        char[] out = jobText.toCharArray();
        boolean excludedSection = false;
        int lineStart = 0;
        for (String line : jobText.split("\n", -1)) {
            String trimmed = line.trim();
            if (ROLE_HEADING.matcher(trimmed).find()) {
                excludedSection = false;
            } else if ((trimmed.length() <= 60 && OTHER_HEADING.matcher(trimmed).find())
                    || INLINE_OTHER_HEADING.matcher(trimmed).find()) {
                excludedSection = true;
            }
            if (excludedSection) {
                blank(out, lineStart, lineStart + line.length());
            } else {
                maskSentences(out, line, lineStart);
            }
            lineStart += line.length() + 1;
        }
        return new String(out);
    }

    private static void maskSentences(char[] out, String line, int offset) {
        int from = 0;
        Matcher breaks = SENTENCE_BREAK.matcher(line);
        while (from < line.length()) {
            int to = breaks.find(from + 1) ? breaks.start() : line.length();
            if (NON_REQUIREMENT_SENTENCE.matcher(line.substring(from, to)).find()) {
                blank(out, offset + from, offset + to);
            }
            from = to;
        }
    }

    private static void blank(char[] out, int from, int to) {
        Arrays.fill(out, from, to, ' ');
    }

    /**
     * Yalnızca gereksinim-dışı bağlama dayanan teknoloji/sertifika/dil gereksinimlerini çıkarır. Aynı ad gereksinim
     * bağlamında da geçiyorsa kayıt korunur.
     */
    public static void removeContextOnly(List<Requirement> requirements, String jobText, List<String> notes) {
        if (jobText == null || jobText.isBlank()) {
            return;
        }
        String relevant = requirementText(jobText);
        String all = squash(jobText);
        String kept = squash(relevant);
        requirements.removeIf(r -> {
            if (r.getCategory() == RequirementCategory.EXPERIENCE || r.getCategory() == RequirementCategory.EDUCATION
                    || !contextOnly(r, jobText, relevant, all, kept)) {
                return false;
            }
            notes.add(r.getName() + " appears only in the company description, benefits or training offers of the posting, "
                    + "so it is not treated as a requirement.");
            return true;
        });
    }

    private static boolean contextOnly(Requirement r, String jobText, String relevant, String all, String kept) {
        var entry = TechnologyCatalog.findForRequirementName(r.getName());
        if (entry.isPresent() && entry.get().matches(jobText)) {
            return !entry.get().matches(relevant);
        }
        String name = squash(r.getName());
        if (!name.isEmpty() && containsWord(all, name)) {
            return !containsWord(kept, name);
        }
        String quote = squash(r.getSourceEvidence());
        return quote.length() >= 12 && all.contains(quote) && !kept.contains(quote);
    }

    private static boolean containsWord(String text, String word) {
        return Pattern.compile("(?<![\\p{L}\\d])" + Pattern.quote(word) + "(?![\\p{L}\\d])").matcher(text).find();
    }

    private static String squash(String s) {
        return s == null ? "" : s.toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+", " ").trim();
    }
}
