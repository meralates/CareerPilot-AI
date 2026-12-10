package com.careerpilot.analysis;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Bilinen teknolojilerin küçük, deterministik kataloğu. İki iş için kullanılır:
 * <ol>
 *   <li>İlişkili ama AYNI OLMAYAN teknolojilerin birbirine eşitlenmesini engellemek (React Native ≠ React,
 *       RabbitMQ ≠ Kafka, Docker ≠ Kubernetes, Spring Boot ≠ Spring Security, LLM entegrasyonu ≠ AI destekli
 *       yazılım geliştirme). İlişkili teknoloji kanıtı en fazla PARTIAL verir.</li>
 *   <li>CV/öneri metinlerinde profilde kanıtı olmayan teknoloji iddialarını yakalamak.</li>
 * </ol>
 * Eş anlamlıları/kapsamı genişletmek burada tek yerde yapılır; katalogda olmayan teknolojiler bu korumadan
 * etkilenmez (AI'nin kararı geçerli kalır).
 */
public final class TechnologyCatalog {

    /** @param id kararlı anahtar; @param display gösterim adı; @param related AYNI OLMAYAN ama ilişkili girdiler;
     *  @param backstop ilanda geçip çıkarılmadıysa gereksinim olarak eklensin mi (belirsiz/genel sözcükler hariç). */
    public record Entry(String id, String display, Pattern pattern, List<String> related, boolean backstop) {

        public boolean matches(String text) {
            return text != null && pattern.matcher(text).find();
        }
    }

    private static final Map<String, Entry> ENTRIES = new LinkedHashMap<>();

    private static void add(String id, String display, String regex, boolean backstop, String... related) {
        ENTRIES.put(id, new Entry(id, display, Pattern.compile(regex, Pattern.CASE_INSENSITIVE), List.of(related), backstop));
    }

    // Sıra önemlidir: ADI eşleştirirken daha özgül girdiler (spring-security, react-native) önce denenir.
    static {
        add("spring-security", "Spring Security", "\\bspring[\\s-]*security\\b", true, "spring-boot", "spring");
        add("spring-boot", "Spring Boot", "\\bspring[\\s-]*boot\\b", true, "spring-security", "spring");
        add("spring", "Spring", "\\bspring\\b", false, "spring-boot", "spring-security");
        add("react-native", "React Native", "\\breact[\\s-]*native\\b", true, "react");
        add("react", "React", "\\breact(?:\\.?js)?\\b(?![\\s-]*native)", true, "react-native");
        add("angular", "Angular", "\\bangular(?:js)?\\b", true);
        add("vue", "Vue", "\\bvue(?:\\.?js)?\\b", true);
        add("kafka", "Kafka", "\\bkafka\\b", true, "rabbitmq");
        add("rabbitmq", "RabbitMQ", "\\brabbit[\\s-]?mq\\b", true, "kafka");
        add("kubernetes", "Kubernetes", "\\bkubernetes\\b|\\bk8s\\b", true, "docker", "openshift");
        add("openshift", "OpenShift", "\\bopenshift\\b", true, "kubernetes", "docker");
        add("docker", "Docker", "\\bdocker(?:file|[\\s-]*compose)?\\b", true, "kubernetes", "openshift");
        add("postgresql", "PostgreSQL", "\\bpostgres(?:ql)?\\b", true, "mysql", "oracle");
        add("oracle", "Oracle", "\\boracle\\b", true, "postgresql", "mysql");
        add("mysql", "MySQL", "\\bmysql\\b|\\bmariadb\\b", true, "postgresql", "oracle");
        add("mongodb", "MongoDB", "\\bmongo(?:db)?\\b", true);
        add("redis", "Redis", "\\bredis\\b", true);
        add("typescript", "TypeScript", "\\btypescript\\b", true, "javascript");
        add("javascript", "JavaScript", "\\bjavascript\\b|\\bes6\\b", true, "typescript");
        add("java", "Java", "\\bjava\\b", true, "kotlin");
        add("kotlin", "Kotlin", "\\bkotlin\\b", true, "java");
        add("csharp", "C#", "(?<![\\w])c#", true, "dotnet");
        add("dotnet", ".NET", "\\.net\\b|\\bdotnet\\b", true, "csharp");
        add("python", "Python", "\\bpython\\b", true);
        add("node", "Node.js", "\\bnode(?:\\.?js)?\\b", true, "javascript");
        add("graphql", "GraphQL", "\\bgraphql\\b", true);
        add("rest", "REST API", "\\brest(?:ful)?\\s+(?:web\\s+)?(?:api|apis|service|services)\\b|\\brestful\\b", true);
        add("microservices", "Microservices", "\\bmicro[\\s-]?services?\\b", true);
        add("aws", "AWS", "\\baws\\b|\\bamazon web services\\b", true, "azure", "gcp");
        add("azure", "Azure", "\\bazure\\b", true, "aws", "gcp");
        add("gcp", "GCP", "\\bgcp\\b|\\bgoogle cloud\\b", true, "aws", "azure");
        add("terraform", "Terraform", "\\bterraform\\b", true);
        add("llm-integration", "AI/LLM Integration",
                "\\bllms?\\b|\\bopenai\\b|\\bopenrouter\\b|\\blangchain\\b|\\bgenerative ai\\b|\\bprompt engineering\\b", true,
                "ai-assisted-dev");
        add("ai-assisted-dev", "AI-assisted development",
                "\\bai[\\s-]*assisted\\b|\\bcopilot\\b|\\bcursor\\b|\\bclaude code\\b|\\bvibe[\\s-]?coding\\b", true,
                "llm-integration");
    }

    private TechnologyCatalog() {
    }

    public static List<Entry> all() {
        return List.copyOf(ENTRIES.values());
    }

    public static Optional<Entry> byId(String id) {
        return Optional.ofNullable(ENTRIES.get(id));
    }

    /** Gereksinim ADINA karşılık gelen katalog girdisi (ilk, en özgül eşleşme). */
    public static Optional<Entry> findForRequirementName(String requirementName) {
        if (requirementName == null) {
            return Optional.empty();
        }
        for (Entry entry : ENTRIES.values()) {
            if (entry.matches(requirementName)) {
                return Optional.of(entry);
            }
        }
        return Optional.empty();
    }

    /** Metinde adı geçen tüm girdiler (sıra korunur). */
    public static List<Entry> mentionedIn(String text) {
        List<Entry> found = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return found;
        }
        for (Entry entry : ENTRIES.values()) {
            if (entry.matches(text)) {
                found.add(entry);
            }
        }
        return found;
    }

    public static boolean isMentioned(Entry entry, String text) {
        return entry.matches(text);
    }

    public static String normalizeForSearch(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT);
    }
}
