package com.careerpilot.ai.schema;

import com.careerpilot.ai.AiResponseValidationException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Ham JSON'u ayrıştırır, enum/tarih/uzunlukları normalleştirir. Bozuk JSON → {@link AiResponseValidationException}. */
@Component
public class JobPostingExtractionValidator {

    private static final Set<String> WORK_MODELS = Set.of("REMOTE", "HYBRID", "ON_SITE");
    private static final Set<String> EMPLOYMENT_TYPES = Set.of("FULL_TIME", "PART_TIME", "INTERNSHIP", "FREELANCE", "CONTRACT");
    private static final int MAX_TECH = 40;

    private final ObjectMapper objectMapper;

    public JobPostingExtractionValidator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public JobPostingExtractionResult parseAndValidate(String rawJson) {
        JobPostingExtractionResult parsed;
        try {
            parsed = objectMapper.readValue(rawJson, JobPostingExtractionResult.class);
        } catch (JsonProcessingException ex) {
            throw new AiResponseValidationException("AI response was not valid JSON", ex);
        }
        if (parsed == null) {
            throw new AiResponseValidationException("AI response JSON was empty");
        }
        List<String> tech = parsed.technicalRequirements() == null ? List.of()
                : parsed.technicalRequirements().stream().filter(t -> t != null && !t.isBlank())
                        .map(String::trim).filter(t -> t.length() <= 100).distinct().limit(MAX_TECH).toList();
        return new JobPostingExtractionResult(
                clean(parsed.company(), 150), clean(parsed.jobTitle(), 150), clean(parsed.location(), 150),
                enumOrNull(parsed.workModel(), WORK_MODELS), enumOrNull(parsed.employmentType(), EMPLOYMENT_TYPES),
                clean(parsed.seniority(), 50), clean(parsed.experienceRequirements(), 500), validDate(parsed.applicationDeadline()),
                tech, clean(parsed.source(), 100));
    }

    private String clean(String value, int max) {
        if (value == null || value.isBlank() || value.equalsIgnoreCase("null") || value.equalsIgnoreCase("n/a")) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
    }

    private String enumOrNull(String value, Set<String> allowed) {
        if (value == null) {
            return null;
        }
        String key = value.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z]+", "_");
        if (key.equals("ONSITE") || key.equals("ON_SITE_")) {
            key = "ON_SITE";
        }
        return allowed.contains(key) ? key : null;
    }

    private String validDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim()).toString();
        } catch (DateTimeParseException ex) {
            return null;
        }
    }
}
