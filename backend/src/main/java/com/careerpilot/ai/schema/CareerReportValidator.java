package com.careerpilot.ai.schema;

import com.careerpilot.ai.AiResponseValidationException;
import com.careerpilot.ai.schema.CareerReportExtractionResult.ReportItem;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.springframework.stereotype.Component;

/** Ham rapor JSON'unu ayrıştırır; başlığı boş öğeleri eler, bölümleri sınırlar. Tamamen boş rapor reddedilir. */
@Component
public class CareerReportValidator {

    private static final int MAX_ITEMS = 8;

    private final ObjectMapper objectMapper;

    public CareerReportValidator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public CareerReportExtractionResult parseAndValidate(String rawJson) {
        CareerReportExtractionResult parsed;
        try {
            parsed = objectMapper.readValue(rawJson, CareerReportExtractionResult.class);
        } catch (JsonProcessingException ex) {
            throw new AiResponseValidationException("AI response was not valid JSON", ex);
        }
        if (parsed == null) {
            throw new AiResponseValidationException("AI response JSON was empty");
        }
        ReportItem position = valid(parsed.currentCareerPosition()) ? parsed.currentCareerPosition() : null;
        CareerReportExtractionResult cleaned = new CareerReportExtractionResult(
                position, items(parsed.strengths()), items(parsed.prioritySkillGaps()),
                items(parsed.recurringMandatoryRequirements()), items(parsed.suitableTargetRoles()),
                items(parsed.applicationStrategy()), items(parsed.learningPriorities()), items(parsed.nextActions()),
                parsed.dataLimitations() == null ? List.of()
                        : parsed.dataLimitations().stream().filter(s -> s != null && !s.isBlank()).limit(MAX_ITEMS).toList());
        boolean empty = position == null && cleaned.strengths().isEmpty() && cleaned.prioritySkillGaps().isEmpty()
                && cleaned.suitableTargetRoles().isEmpty() && cleaned.applicationStrategy().isEmpty()
                && cleaned.learningPriorities().isEmpty() && cleaned.nextActions().isEmpty();
        if (empty) {
            throw new AiResponseValidationException("AI report contained no usable sections");
        }
        return cleaned;
    }

    private boolean valid(ReportItem item) {
        return item != null && item.title() != null && !item.title().isBlank();
    }

    private List<ReportItem> items(List<ReportItem> raw) {
        return raw == null ? List.of() : raw.stream().filter(this::valid).limit(MAX_ITEMS).toList();
    }
}
