package com.careerpilot.analysis;

import com.careerpilot.analysis.dto.BulkJobAnalysisRequest;
import com.careerpilot.analysis.dto.BulkJobAnalysisResponse;
import com.careerpilot.analysis.dto.JobPostingAnalysisStatus;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/bulk-job-analysis")
public class BulkJobAnalysisController {

    private final BulkJobAnalysisService bulkJobAnalysisService;

    public BulkJobAnalysisController(BulkJobAnalysisService bulkJobAnalysisService) {
        this.bulkJobAnalysisService = bulkJobAnalysisService;
    }

    @GetMapping("/candidates")
    public List<JobPostingAnalysisStatus> candidates(
            @RequestParam(required = false) String search, @RequestParam(required = false) String seniority) {
        return bulkJobAnalysisService.candidates(search, seniority);
    }

    @PostMapping
    public BulkJobAnalysisResponse analyze(@Valid @RequestBody BulkJobAnalysisRequest request) {
        return bulkJobAnalysisService.analyze(request.jobPostingIds());
    }
}
