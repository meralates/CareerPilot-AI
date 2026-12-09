package com.careerpilot.ai.schema;

import com.careerpilot.ai.AiResponseValidationException;
import com.careerpilot.ai.schema.JobRequirementExtractionResult.RawJobRequirementItem;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.springframework.stereotype.Component;

/** Birleşik analiz yanıtının yapısal doğrulaması; kanıt/gerçeklik denetimi {@code OpportunityAnalysisService}'tedir. */
@Component
public class OpportunityAnalysisValidator {

    private static final int MAX_REQUIREMENTS = 60;

    private final ObjectMapper objectMapper;

    public OpportunityAnalysisValidator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public OpportunityAnalysisResult parseAndValidate(String rawJson) {
        OpportunityAnalysisResult parsed;
        try {
            parsed = objectMapper.readValue(rawJson, OpportunityAnalysisResult.class);
        } catch (JsonProcessingException ex) {
            throw new AiResponseValidationException("AI response was not valid JSON", ex);
        }
        if (parsed == null) {
            throw new AiResponseValidationException("AI response JSON was empty");
        }
        List<RawJobRequirementItem> requirements = parsed.requirements() == null ? List.of()
                : parsed.requirements().stream()
                        .filter(i -> i != null && notBlank(i.name()) && notBlank(i.category()))
                        .limit(MAX_REQUIREMENTS).toList();
        if (requirements.isEmpty()) {
            // Gereksinim çıkarılamadıysa ilan okunmamış/anlamsız demektir: sahte bir sonuç üretilmez.
            throw new AiResponseValidationException(
                    "The AI could not find any job requirements in this text. Make sure it is a job description.");
        }
        return new OpportunityAnalysisResult(parsed.job(), requirements, parsed.assessment(), parsed.cvStrategy(),
                parsed.projects() == null ? List.of() : parsed.projects(),
                parsed.nextActions() == null ? List.of() : parsed.nextActions());
    }

    private boolean notBlank(String v) {
        return v != null && !v.isBlank();
    }
}
