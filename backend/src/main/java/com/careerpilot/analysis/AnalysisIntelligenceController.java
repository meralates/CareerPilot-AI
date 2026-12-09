package com.careerpilot.analysis;

import com.careerpilot.analysis.dto.AnalysisHistoryEntry;
import com.careerpilot.analysis.dto.AnalyzeSelectedDtos;
import com.careerpilot.analysis.dto.RejectionAnalysisResponse;
import com.careerpilot.analysis.dto.SkillGapResponse;
import com.careerpilot.profile.dto.SkillResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Insights'ın 2. ve 3. alt bölümü ile analiz geçmişi için uç noktalar (Sprint 6). */
@RestController
@RequestMapping("/api")
public class AnalysisIntelligenceController {

    private final MarketSkillGapService skillGapService;
    private final RejectionAnalysisService rejectionService;
    private final AnalysisHistoryService historyService;
    private final SkillGapLearningGoalService learningGoalService;
    private final CareerRecommendationService recommendationService;

    public AnalysisIntelligenceController(MarketSkillGapService skillGapService, RejectionAnalysisService rejectionService,
            AnalysisHistoryService historyService, SkillGapLearningGoalService learningGoalService,
            CareerRecommendationService recommendationService) {
        this.recommendationService = recommendationService;
        this.skillGapService = skillGapService;
        this.rejectionService = rejectionService;
        this.historyService = historyService;
        this.learningGoalService = learningGoalService;
    }

    @GetMapping("/insights/skill-gap")
    public SkillGapResponse skillGap(@RequestParam(required = false) String role, @RequestParam(required = false) String seniority) {
        return skillGapService.analyze(role, seniority);
    }

    @GetMapping("/insights/recommendations")
    public com.careerpilot.analysis.dto.CareerRecommendationsResponse recommendations() {
        return recommendationService.recommendations();
    }

    @GetMapping("/insights/rejections")
    public RejectionAnalysisResponse rejections() {
        return rejectionService.analyze();
    }

    @PostMapping("/insights/skill-gap/learning-goal")
    public SkillResponse addLearningGoal(@Valid @RequestBody LearningGoalFromGapRequest request) {
        return learningGoalService.addLearningGoal(request.skillName(), request.targetLevel());
    }

    @GetMapping("/analysis/history")
    public List<AnalysisHistoryEntry> history() {
        return historyService.history();
    }

    @PostMapping("/analysis/run-selected")
    public AnalyzeSelectedDtos.Response runSelected(@Valid @RequestBody AnalyzeSelectedDtos.Request request) {
        return historyService.analyzeSelected(request.jobPostingIds());
    }

    public record LearningGoalFromGapRequest(@NotBlank @Size(max = 100) String skillName, @Min(1) @Max(5) Short targetLevel) {
    }
}
