package com.careerpilot.job;

import com.careerpilot.common.PagedResponse;
import com.careerpilot.common.ResourceNotFoundException;
import com.careerpilot.job.dto.JobPostingRequest;
import com.careerpilot.job.dto.JobPostingResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JobPostingService {

    private final JobPostingRepository jobPostingRepository;
    private final com.careerpilot.common.CurrentUser currentUser;

    public JobPostingService(JobPostingRepository jobPostingRepository, com.careerpilot.common.CurrentUser currentUser) {
        this.jobPostingRepository = jobPostingRepository;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public PagedResponse<JobPostingResponse> search(String search, String seniority, WorkMode workMode, Pageable pageable) {
        return PagedResponse.of(
                jobPostingRepository.search(currentUser.id(), blankToNull(search), blankToNull(seniority), workMode, pageable)
                        .map(JobPostingResponse::from));
    }

    @Transactional(readOnly = true)
    public JobPostingResponse get(Long id) {
        return JobPostingResponse.from(findOrThrow(id));
    }

    @Transactional(readOnly = true)
    public JobPosting findOrThrow(Long id) {
        return jobPostingRepository.findByIdAndOwnerId(id, currentUser.id())
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found: " + id));
    }

    @Transactional
    public JobPostingResponse create(JobPostingRequest request) {
        JobPosting jobPosting = new JobPosting();
        jobPosting.setOwnerId(currentUser.id());
        apply(jobPosting, request);
        return JobPostingResponse.from(jobPostingRepository.save(jobPosting));
    }

    @Transactional
    public JobPostingResponse update(Long id, JobPostingRequest request) {
        JobPosting jobPosting = findOrThrow(id);
        apply(jobPosting, request);
        return JobPostingResponse.from(jobPosting);
    }

    @Transactional
    public void delete(Long id) {
        jobPostingRepository.delete(findOrThrow(id));
    }

    private void apply(JobPosting jobPosting, JobPostingRequest request) {
        jobPosting.setCompany(request.company());
        jobPosting.setPosition(request.position());
        jobPosting.setSeniority(request.seniority());
        jobPosting.setLocation(request.location());
        jobPosting.setWorkMode(request.workMode());
        jobPosting.setUrl(request.url());
        jobPosting.setFullText(request.fullText());
        jobPosting.setSalary(request.salary());
        jobPosting.setDeadline(request.deadline());
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }
}
