package com.careerpilot.analysis.opportunity;

import com.careerpilot.analysis.opportunity.OpportunityDtos.AnalyzeRequest;
import com.careerpilot.analysis.opportunity.OpportunityDtos.OpportunityResponse;
import com.careerpilot.analysis.opportunity.OpportunityDtos.SaveResult;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Dashboard AI Job Analyzer uç noktaları (Sprint 7). */
@RestController
@RequestMapping("/api/opportunities")
public class OpportunityController {

    private final OpportunityAnalysisService service;

    public OpportunityController(OpportunityAnalysisService service) {
        this.service = service;
    }

    @PostMapping("/analyze")
    public OpportunityResponse analyze(@Valid @RequestBody AnalyzeRequest request) {
        return service.analyze(request);
    }

    @GetMapping("/{jobPostingId}")
    public OpportunityResponse get(@PathVariable Long jobPostingId) {
        return service.get(jobPostingId);
    }

    @PostMapping("/{jobPostingId}/save")
    public SaveResult save(@PathVariable Long jobPostingId) {
        return service.save(jobPostingId);
    }

    @PostMapping("/{jobPostingId}/track")
    public SaveResult track(@PathVariable Long jobPostingId) {
        return service.track(jobPostingId);
    }
}
