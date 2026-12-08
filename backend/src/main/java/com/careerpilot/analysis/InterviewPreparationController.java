package com.careerpilot.analysis;

import com.careerpilot.analysis.dto.InterviewPreparationResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jobs/{jobId}/interview-preparation")
public class InterviewPreparationController {

    private final InterviewPreparationService interviewPreparationService;

    public InterviewPreparationController(InterviewPreparationService interviewPreparationService) {
        this.interviewPreparationService = interviewPreparationService;
    }

    @PostMapping
    public InterviewPreparationResponse analyze(@PathVariable Long jobId, @RequestParam(defaultValue = "false") boolean force) {
        return interviewPreparationService.analyze(jobId, force);
    }

    @GetMapping
    public InterviewPreparationResponse getLatest(@PathVariable Long jobId) {
        return interviewPreparationService.getLatest(jobId);
    }
}
