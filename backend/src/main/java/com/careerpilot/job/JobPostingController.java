package com.careerpilot.job;

import com.careerpilot.common.PagedResponse;
import com.careerpilot.job.dto.JobPostingRequest;
import com.careerpilot.job.dto.JobPostingResponse;
import com.careerpilot.network.dto.ContactResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jobs")
public class JobPostingController {

    private final JobPostingService jobPostingService;
    private final JobPostingContactsService jobPostingContactsService;

    public JobPostingController(JobPostingService jobPostingService, JobPostingContactsService jobPostingContactsService) {
        this.jobPostingService = jobPostingService;
        this.jobPostingContactsService = jobPostingContactsService;
    }

    @GetMapping
    public PagedResponse<JobPostingResponse> search(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String seniority,
            @RequestParam(required = false) WorkMode workMode,
            Pageable pageable) {
        return jobPostingService.search(search, seniority, workMode, pageable);
    }

    @GetMapping("/{id}")
    public JobPostingResponse get(@PathVariable Long id) {
        return jobPostingService.get(id);
    }

    /** İlan detayında aynı şirkette kayıtlı network bağlantılarını gösterir (FR-05). */
    @GetMapping("/{id}/contacts")
    public List<ContactResponse> sameCompanyContacts(@PathVariable Long id) {
        return jobPostingContactsService.findContactsAtSameCompany(id);
    }

    @PostMapping
    public ResponseEntity<JobPostingResponse> create(@Valid @RequestBody JobPostingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(jobPostingService.create(request));
    }

    @PutMapping("/{id}")
    public JobPostingResponse update(@PathVariable Long id, @Valid @RequestBody JobPostingRequest request) {
        return jobPostingService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        jobPostingService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
