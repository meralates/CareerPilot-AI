package com.careerpilot.roadmap;

import com.careerpilot.roadmap.dto.MonthContentResponse;
import com.careerpilot.roadmap.dto.MonthlyPlanResponse;
import com.careerpilot.roadmap.dto.PracticalTaskResponse;
import com.careerpilot.roadmap.dto.RoadmapResponse;
import com.careerpilot.roadmap.dto.RoadmapSummaryResponse;
import com.careerpilot.roadmap.dto.SkillTargetResponse;
import com.careerpilot.roadmap.dto.TopicResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.type.CollectionType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Roadmap + görev/konu/yetkinlik satırlarından yanıt üretir; ilerleme her zaman gerçek görev durumlarından hesaplanır. */
@Component
public class RoadmapMapper {

    private final RoadmapTaskRepository taskRepository;
    private final RoadmapTopicRepository topicRepository;
    private final RoadmapSkillTargetRepository skillTargetRepository;
    private final ObjectMapper objectMapper;

    public RoadmapMapper(RoadmapTaskRepository taskRepository, RoadmapTopicRepository topicRepository,
            RoadmapSkillTargetRepository skillTargetRepository, ObjectMapper objectMapper) {
        this.taskRepository = taskRepository;
        this.topicRepository = topicRepository;
        this.skillTargetRepository = skillTargetRepository;
        this.objectMapper = objectMapper;
    }

    public RoadmapResponse toResponse(Roadmap roadmap) {
        List<MonthContentResponse> contents = readContent(roadmap.getContent());
        Map<Integer, MonthContentResponse> contentByMonth =
                contents.stream().collect(Collectors.toMap(MonthContentResponse::monthIndex, Function.identity(), (a, b) -> a));
        List<PracticalTaskResponse> tasks = taskRepository.findByRoadmapIdOrderByMonthIndexAscIdAsc(roadmap.getId())
                .stream().map(PracticalTaskResponse::from).toList();
        List<TopicResponse> topics = topicRepository.findByRoadmapIdOrderByMonthIndexAscIdAsc(roadmap.getId())
                .stream().map(TopicResponse::from).toList();

        // Süre kadar ay her zaman gösterilir (manuel planda içerik yok; görev/konu taşınabilsin diye boş aylar da gerekir).
        int horizon = Math.max(roadmap.getHorizonMonths(),
                tasks.stream().mapToInt(PracticalTaskResponse::monthIndex).max().orElse(0));
        List<MonthlyPlanResponse> months = new ArrayList<>();
        for (int m = 1; m <= horizon; m++) {
            final int month = m;
            MonthContentResponse content = contentByMonth.getOrDefault(
                    m, new MonthContentResponse(m, null, List.of(), List.of(), List.of(), List.of(), null));
            months.add(MonthlyPlanResponse.from(
                    content,
                    topics.stream().filter(t -> t.monthIndex() == month).toList(),
                    tasks.stream().filter(t -> t.monthIndex() == month).toList()));
        }
        List<SkillTargetResponse> targets = skillTargetRepository.findByRoadmapIdOrderByIdAsc(roadmap.getId())
                .stream().map(SkillTargetResponse::from).toList();
        return RoadmapResponse.from(roadmap, parseIds(roadmap.getSourceJobPostingIds()), targets, months);
    }

    public RoadmapSummaryResponse toSummary(Roadmap roadmap) {
        List<RoadmapTask> tasks = taskRepository.findByRoadmapIdOrderByMonthIndexAscIdAsc(roadmap.getId());
        int done = (int) tasks.stream().filter(t -> t.getStatus() == RoadmapTaskStatus.DONE).count();
        return RoadmapSummaryResponse.from(roadmap, done, tasks.size());
    }

    public List<Long> parseIds(String joined) {
        if (joined == null || joined.isBlank() || joined.equals("none")) {
            return List.of();
        }
        return Arrays.stream(joined.split(",")).map(Long::parseLong).toList();
    }

    public String writeContent(List<MonthContentResponse> months) {
        try {
            return objectMapper.writeValueAsString(months);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not serialize validated roadmap content", ex);
        }
    }

    private List<MonthContentResponse> readContent(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            CollectionType listType = objectMapper.getTypeFactory().constructCollectionType(List.class, MonthContentResponse.class);
            return objectMapper.readValue(json, listType);
        } catch (Exception ex) {
            throw new IllegalStateException("Stored roadmap content is not valid JSON", ex);
        }
    }
}
