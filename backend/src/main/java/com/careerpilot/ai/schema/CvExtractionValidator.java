package com.careerpilot.ai.schema;

import com.careerpilot.ai.AiResponseValidationException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.function.Predicate;
import org.springframework.stereotype.Component;

/**
 * AI'nin ham JSON yanıtını {@link CvExtractionResult}'a dönüştürür ve doğrular. Doğrulanmamış
 * hiçbir AI çıktısı veritabanına yazılmaz: bozuk JSON burada {@link AiResponseValidationException}
 * olarak yükseltilir, kimlik alanı eksik tekil öğeler ise sessizce elenir (bütün yanıtı
 * reddetmek yerine).
 */
@Component
public class CvExtractionValidator {

    private static final int MAX_ITEMS_PER_CATEGORY = 50;

    private final ObjectMapper objectMapper;

    public CvExtractionValidator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public CvExtractionResult parseAndValidate(String rawJson) {
        CvExtractionResult parsed;
        try {
            parsed = objectMapper.readValue(rawJson, CvExtractionResult.class);
        } catch (JsonProcessingException ex) {
            throw new AiResponseValidationException("AI response was not valid JSON", ex);
        }
        if (parsed == null) {
            throw new AiResponseValidationException("AI response JSON was empty");
        }

        return new CvExtractionResult(
                clean(parsed.education(), item -> isBlank(item.institution())),
                clean(parsed.workExperience(), item -> isBlank(item.company()) && isBlank(item.title())),
                clean(parsed.internships(), item -> isBlank(item.company()) && isBlank(item.title())),
                clean(parsed.technicalSkills(), item -> isBlank(item.name())),
                clean(parsed.projects(), item -> isBlank(item.name())),
                clean(parsed.certifications(), item -> isBlank(item.name())),
                clean(parsed.languages(), item -> isBlank(item.name())));
    }

    private <T> List<T> clean(List<T> items, Predicate<T> isMissingKeyField) {
        if (items == null) {
            return List.of();
        }
        return items.stream()
                .filter(item -> !isMissingKeyField.test(item))
                .limit(MAX_ITEMS_PER_CATEGORY)
                .toList();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
