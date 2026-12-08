package com.careerpilot.ai.schema;

import com.careerpilot.ai.AiResponseValidationException;
import com.careerpilot.ai.schema.InterviewPreparationExtractionResult.RawStudyTopicItem;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * AI'nin ham JSON yanıtını {@link InterviewPreparationExtractionResult}'a dönüştürür ve
 * yapısal olarak doğrular. Bozuk JSON burada {@link AiResponseValidationException} olarak
 * yükseltilir; konu/gerekçe alanı eksik tekil başlıklar ise sessizce elenir (bkz.
 * {@code JobRequirementExtractionValidator}, aynı desen).
 */
@Component
public class InterviewPreparationValidator {

    private static final int MAX_TOPICS = 20;

    private final ObjectMapper objectMapper;

    public InterviewPreparationValidator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public InterviewPreparationExtractionResult parseAndValidate(String rawJson) {
        InterviewPreparationExtractionResult parsed;
        try {
            parsed = objectMapper.readValue(rawJson, InterviewPreparationExtractionResult.class);
        } catch (JsonProcessingException ex) {
            throw new AiResponseValidationException("AI response was not valid JSON", ex);
        }
        if (parsed == null) {
            throw new AiResponseValidationException("AI response JSON was empty");
        }

        List<RawStudyTopicItem> items = parsed.topics();
        if (items == null) {
            return new InterviewPreparationExtractionResult(List.of());
        }

        List<RawStudyTopicItem> cleaned = items.stream()
                .filter(item -> !isBlank(item.topic()) && !isBlank(item.reason()))
                .limit(MAX_TOPICS)
                .toList();
        return new InterviewPreparationExtractionResult(cleaned);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
