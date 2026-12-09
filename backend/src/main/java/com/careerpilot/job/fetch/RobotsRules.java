package com.careerpilot.job.fetch;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * robots.txt (RFC 9309) alt kümesi: User-agent grupları, Allow/Disallow, {@code *} ve {@code $} desenleri,
 * en uzun eşleşme kazanır (eşitlikte Allow). Bot adına özel grup varsa o, yoksa {@code *} grubu uygulanır.
 */
final class RobotsRules {

    private RobotsRules() {
    }

    private record Rule(boolean allow, Pattern pattern, int length) {
    }

    static boolean isAllowed(String robotsTxt, String agentToken, String pathWithQuery) {
        String agent = agentToken.toLowerCase(Locale.ROOT);
        List<Rule> specific = new ArrayList<>();
        List<Rule> wildcard = new ArrayList<>();
        boolean haveSpecific = false;
        boolean haveWildcard = false;

        List<String> groupAgents = new ArrayList<>();
        boolean readingAgents = false;
        for (String raw : robotsTxt.split("\\R")) {
            String line = raw.contains("#") ? raw.substring(0, raw.indexOf('#')) : raw;
            int colon = line.indexOf(':');
            if (colon < 0) {
                continue;
            }
            String field = line.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            String value = line.substring(colon + 1).trim();
            if (field.equals("user-agent")) {
                if (!readingAgents) {
                    groupAgents = new ArrayList<>();
                    readingAgents = true;
                }
                groupAgents.add(value.toLowerCase(Locale.ROOT));
                continue;
            }
            readingAgents = false;
            if (!field.equals("allow") && !field.equals("disallow")) {
                continue;
            }
            boolean forSpecific = groupAgents.stream().anyMatch(a -> !a.equals("*") && !a.isEmpty() && agent.contains(a));
            boolean forWildcard = groupAgents.contains("*");
            if (forSpecific) {
                haveSpecific = true;
            }
            if (forWildcard) {
                haveWildcard = true;
            }
            if (value.isEmpty()) {
                continue; // boş Disallow = her şeye izin; kural eklemeye gerek yok
            }
            Rule rule = new Rule(field.equals("allow"), compile(value), value.length());
            if (forSpecific) {
                specific.add(rule);
            }
            if (forWildcard) {
                wildcard.add(rule);
            }
        }
        List<Rule> rules = haveSpecific ? specific : (haveWildcard ? wildcard : List.of());
        Rule best = null;
        for (Rule rule : rules) {
            if (rule.pattern().matcher(pathWithQuery).lookingAt()
                    && (best == null || rule.length() > best.length()
                            || (rule.length() == best.length() && rule.allow() && !best.allow()))) {
                best = rule;
            }
        }
        return best == null || best.allow();
    }

    private static Pattern compile(String value) {
        StringBuilder regex = new StringBuilder();
        for (char c : value.toCharArray()) {
            if (c == '*') {
                regex.append(".*");
            } else if (c == '$') {
                regex.append("$");
            } else {
                regex.append(Pattern.quote(String.valueOf(c)));
            }
        }
        return Pattern.compile(regex.toString());
    }
}
