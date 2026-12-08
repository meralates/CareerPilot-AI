package com.careerpilot.analysis;

import com.careerpilot.analysis.dto.JobAnalysisResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jobs/{jobId}/analysis")
public class JobAnalysisController {

    private final JobAnalysisService jobAnalysisService;

    public JobAnalysisController(JobAnalysisService jobAnalysisService) {
        this.jobAnalysisService = jobAnalysisService;
    }

    @PostMapping
    public JobAnalysisResponse analyze(@PathVariable Long jobId, @RequestParam(defaultValue = "false") boolean force) {
        return jobAnalysisService.analyze(jobId, force);
    }

    @GetMapping
    public JobAnalysisResponse getLatest(@PathVariable Long jobId) {
        return jobAnalysisService.getLatest(jobId);
    }
}
