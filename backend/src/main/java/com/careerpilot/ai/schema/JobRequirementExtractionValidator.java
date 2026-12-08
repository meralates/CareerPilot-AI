package com.careerpilot.ai.schema;

import com.careerpilot.ai.AiResponseValidationException;
import com.careerpilot.ai.schema.JobRequirementExtractionResult.RawJobRequirementItem;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * AI'nin ham JSON yanıtını {@link JobRequirementExtractionResult}'a dönüştürür ve yapısal olarak
 * doğrular. Bozuk JSON burada {@link AiResponseValidationException} olarak yükseltilir; kimlik
 * alanı (ad/kategori) eksik tekil gereksinimler ise sessizce elenir — tüm yanıtı reddetmek yerine
 * (bkz. {@code CvExtractionValidator}, aynı desen). Enum alanlarının (category/importance/
 * matchStatus) {@code com.careerpilot.analysis} enum'larına güvenli dönüşümü kasıtlı olarak burada
 * YAPILMAZ — {@code ai} modülü {@code analysis}'a bağımlı olamaz (bkz. CLAUDE.md modül bağımlılık
 * yönü); bu dönüşüm çağıran {@code JobAnalysisService} içinde yapılır.
 */
@Component
public class JobRequirementExtractionValidator {

    private static final int MAX_REQUIREMENTS = 60;

    private final ObjectMapper objectMapper;

    public JobRequirementExtractionValidator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public JobRequirementExtractionResult parseAndValidate(String rawJson) {
        JobRequirementExtractionResult parsed;
        try {
            parsed = objectMapper.readValue(rawJson, JobRequirementExtractionResult.class);
        } catch (JsonProcessingException ex) {
            throw new AiResponseValidationException("AI response was not valid JSON", ex);
        }
        if (parsed == null) {
            throw new AiResponseValidationException("AI response JSON was empty");
        }

        List<RawJobRequirementItem> items = parsed.requirements();
        if (items == null) {
            return new JobRequirementExtractionResult(List.of());
        }

        List<RawJobRequirementItem> cleaned = items.stream()
                .filter(item -> !isBlank(item.name()) && !isBlank(item.category()))
                .limit(MAX_REQUIREMENTS)
                .toList();
        return new JobRequirementExtractionResult(cleaned);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
