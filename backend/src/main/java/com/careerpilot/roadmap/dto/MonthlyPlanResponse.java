package com.careerpilot.roadmap.dto;

import com.careerpilot.roadmap.RoadmapTaskStatus;
import java.util.List;

public record MonthlyPlanResponse(
        int monthIndex,
        String objective,
        List<String> prioritySkills,
        List<String> technicalSubtopics,
        List<String> suggestedPortfolioProjects,
        List<String> completionCriteria,
        String skillGapRationale,
        List<TopicResponse> topics,
        List<PracticalTaskResponse> tasks,
        int completedTaskCount,
        int totalTaskCount) {

    public static MonthlyPlanResponse from(
            MonthContentResponse content, List<TopicResponse> topics, List<PracticalTaskResponse> tasks) {
        long completed = tasks.stream().filter(t -> t.status() == RoadmapTaskStatus.DONE).count();
        return new MonthlyPlanResponse(
                content.monthIndex(),
                content.objective(),
                content.prioritySkills(),
                content.technicalSubtopics(),
                content.suggestedPortfolioProjects(),
                content.completionCriteria(),
                content.skillGapRationale(),
                topics,
                tasks,
                (int) completed,
                tasks.size());
    }
}
