package com.careerpilot.job;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;

/** {@code job_posting.technical_requirements} sütunu için JSON dizisi dönüşümü. */
public final class TechnicalRequirementsCodec {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private TechnicalRequirementsCodec() {
    }

    public static String write(List<String> items) {
        if (items == null) {
            return null;
        }
        List<String> cleaned = items.stream().filter(i -> i != null && !i.isBlank()).map(String::trim).distinct().toList();
        if (cleaned.isEmpty()) {
            return null;
        }
        try {
            return MAPPER.writeValueAsString(cleaned);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not serialize technical requirements", ex);
        }
    }

    public static List<String> read(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return MAPPER.readValue(json, new TypeReference<List<String>>() { });
        } catch (Exception ex) {
            return List.of();
        }
    }
}
