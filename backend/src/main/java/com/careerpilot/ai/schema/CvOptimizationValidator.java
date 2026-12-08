package com.careerpilot.ai.schema;

import com.careerpilot.ai.AiResponseValidationException;
import com.careerpilot.ai.schema.CvOptimizationExtractionResult.RawRecommendationItem;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * AI'nin ham JSON yanıtını {@link CvOptimizationExtractionResult}'a dönüştürür ve yapısal olarak
 * doğrular. Bozuk JSON burada {@link AiResponseValidationException} olarak yükseltilir; kimlik
 * alanı (title/category) eksik tekil öneriler ise sessizce elenir — tüm yanıtı reddetmek yerine
 * (bkz. {@code JobRequirementExtractionValidator}, aynı desen). Kanıtsız/uydurma riskine karşı
 * (evidence/currentPhrasing) iş kuralı kontrolü kasıtlı olarak burada YAPILMAZ — {@code ai}
 * modülü {@code analysis}'a bağımlı olamaz; bu kontrol çağıran {@code CvOptimizationService}
 * içinde yapılır.
 */
@Component
public class CvOptimizationValidator {

    private static final int MAX_RECOMMENDATIONS = 40;

    private final ObjectMapper objectMapper;

    public CvOptimizationValidator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public CvOptimizationExtractionResult parseAndValidate(String rawJson) {
        CvOptimizationExtractionResult parsed;
        try {
            parsed = objectMapper.readValue(rawJson, CvOptimizationExtractionResult.class);
        } catch (JsonProcessingException ex) {
            throw new AiResponseValidationException("AI response was not valid JSON", ex);
        }
        if (parsed == null) {
            throw new AiResponseValidationException("AI response JSON was empty");
        }

        List<RawRecommendationItem> items = parsed.recommendations();
        if (items == null) {
            return new CvOptimizationExtractionResult(List.of());
        }

        List<RawRecommendationItem> cleaned = items.stream()
                .filter(item -> !isBlank(item.title()) && !isBlank(item.category()))
                .limit(MAX_RECOMMENDATIONS)
                .toList();
        return new CvOptimizationExtractionResult(cleaned);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
