package com.careerpilot.analysis;

import com.careerpilot.analysis.dto.CvOptimizationResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jobs/{jobId}/cv-optimization")
public class CvOptimizationController {

    private final CvOptimizationService cvOptimizationService;

    public CvOptimizationController(CvOptimizationService cvOptimizationService) {
        this.cvOptimizationService = cvOptimizationService;
    }

    @PostMapping
    public CvOptimizationResponse analyze(
            @PathVariable Long jobId,
            @RequestParam Long resumeId,
            @RequestParam(defaultValue = "false") boolean force) {
        return cvOptimizationService.analyze(jobId, resumeId, force);
    }

    @GetMapping
    public CvOptimizationResponse getLatest(@PathVariable Long jobId, @RequestParam Long resumeId) {
        return cvOptimizationService.getLatest(jobId, resumeId);
    }
}
