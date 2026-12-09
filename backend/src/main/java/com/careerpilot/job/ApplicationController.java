package com.careerpilot.job;

import com.careerpilot.job.dto.ApplicationRequest;
import com.careerpilot.job.dto.ApplicationResponse;
import com.careerpilot.job.dto.InterviewScheduleRequest;
import com.careerpilot.job.dto.StatusChangeRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/applications")
public class ApplicationController {

    private final ApplicationService applicationService;

    public ApplicationController(ApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @GetMapping
    public List<ApplicationResponse> list(@RequestParam(required = false) Long jobPostingId) {
        return applicationService.list(jobPostingId);
    }

    @GetMapping("/{id}")
    public ApplicationResponse get(@PathVariable Long id) {
        return applicationService.get(id);
    }

    @PostMapping
    public ResponseEntity<ApplicationResponse> create(@Valid @RequestBody ApplicationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(applicationService.create(request));
    }

    @PutMapping("/{id}")
    public ApplicationResponse update(@PathVariable Long id, @Valid @RequestBody ApplicationRequest request) {
        return applicationService.update(id, request);
    }

    /** Durum geçmişine yeni bir tarihli kayıt ekler; önceki geçmiş korunur. */
    @PatchMapping("/{id}/feedback")
    public ApplicationResponse updateFeedback(
            @PathVariable Long id, @Valid @RequestBody com.careerpilot.job.dto.ApplicationFeedbackRequest request) {
        return applicationService.updateFeedback(id, request);
    }

    @PatchMapping("/{id}/status")
    public ApplicationResponse changeStatus(@PathVariable Long id, @Valid @RequestBody StatusChangeRequest request) {
        return applicationService.changeStatus(id, request);
    }

    /** Bir INTERVIEW kaydının planlanan zamanını ayarlar/temizler. */
    @PatchMapping("/{id}/status-events/{eventId}/schedule")
    public ApplicationResponse scheduleInterview(
            @PathVariable Long id,
            @PathVariable Long eventId,
            @Valid @RequestBody InterviewScheduleRequest request) {
        return applicationService.scheduleInterview(id, eventId, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        applicationService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
