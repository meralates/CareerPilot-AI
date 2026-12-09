package com.careerpilot.ai.schema;

import com.careerpilot.ai.AiResponseValidationException;
import com.careerpilot.ai.schema.RoadmapExtractionResult.RawMonthlyPlanItem;
import com.careerpilot.ai.schema.RoadmapExtractionResult.RawPracticalTaskItem;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * AI'nin ham JSON yanıtını {@link RoadmapExtractionResult}'a dönüştürür ve yapısal olarak
 * doğrular. Bozuk JSON burada {@link AiResponseValidationException} olarak yükseltilir;
 * {@code monthIndex}/{@code objective} eksik aylar, 1-6 aralığı dışındaki aylar ve yinelenen
 * {@code monthIndex} değerleri (ilk görüleni tutularak) sessizce elenir — tüm yanıtı reddetmek
 * yerine (bkz. {@code JobRequirementExtractionValidator}, aynı desen). {@code description}'ı boş
 * olan görevler elenir; her ay en fazla {@value #MAX_ITEMS_PER_LIST} öğeyle sınırlanır.
 */
@Component
public class RoadmapValidator {

    private static final int HORIZON_MONTHS = 6; // varsayılan (v1 uyumluluğu)
    private static final int MAX_ITEMS_PER_LIST = 12;

    private final ObjectMapper objectMapper;

    public RoadmapValidator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public RoadmapExtractionResult parseAndValidate(String rawJson) {
        return parseAndValidate(rawJson, HORIZON_MONTHS);
    }

    /** {@code horizonMonths}: kullanıcının seçtiği plan süresi; bu aralık dışındaki aylar elenir. */
    public RoadmapExtractionResult parseAndValidate(String rawJson, int horizonMonths) {
        RoadmapExtractionResult parsed;
        try {
            parsed = objectMapper.readValue(rawJson, RoadmapExtractionResult.class);
        } catch (JsonProcessingException ex) {
            throw new AiResponseValidationException("AI response was not valid JSON", ex);
        }
        if (parsed == null) {
            throw new AiResponseValidationException("AI response JSON was empty");
        }

        List<RawMonthlyPlanItem> months = parsed.months();
        if (months == null) {
            return new RoadmapExtractionResult(List.of());
        }

        Map<Integer, RawMonthlyPlanItem> byMonthIndex = new LinkedHashMap<>();
        for (RawMonthlyPlanItem month : months) {
            if (month.monthIndex() == null || isBlank(month.objective())) {
                continue;
            }
            int index = month.monthIndex();
            if (index < 1 || index > horizonMonths || byMonthIndex.containsKey(index)) {
                continue;
            }
            byMonthIndex.put(index, cleanMonth(month));
        }

        List<RawMonthlyPlanItem> cleaned = byMonthIndex.values().stream()
                .sorted((a, b) -> Integer.compare(a.monthIndex(), b.monthIndex()))
                .toList();
        return new RoadmapExtractionResult(cleaned);
    }

    private RawMonthlyPlanItem cleanMonth(RawMonthlyPlanItem month) {
        List<RawPracticalTaskItem> tasks = (month.practicalTasks() == null ? List.<RawPracticalTaskItem>of() : month.practicalTasks())
                .stream()
                .filter(task -> !isBlank(task.description()))
                .limit(MAX_ITEMS_PER_LIST)
                .toList();
        return new RawMonthlyPlanItem(
                month.monthIndex(),
                month.objective(),
                limit(month.prioritySkills()),
                limit(month.technicalSubtopics()),
                tasks,
                limit(month.suggestedPortfolioProjects()),
                limit(month.completionCriteria()),
                month.skillGapRationale());
    }

    private List<String> limit(List<String> values) {
        if (values == null) {
            return List.of();
        }
        return values.stream().filter(v -> !isBlank(v)).limit(MAX_ITEMS_PER_LIST).toList();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
