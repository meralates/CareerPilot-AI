package com.careerpilot.job.discovery;

import com.careerpilot.common.BadRequestException;
import com.careerpilot.common.CurrentUser;
import com.careerpilot.job.ImportOrigin;
import com.careerpilot.job.JobPosting;
import com.careerpilot.job.JobPostingRepository;
import com.careerpilot.job.JobPostingService;
import com.careerpilot.job.WorkMode;
import com.careerpilot.job.dto.JobPostingRequest;
import com.careerpilot.job.dto.JobPostingResponse;
import com.careerpilot.job.discovery.JobDiscoveryProvider.DiscoveredJob;
import com.careerpilot.job.discovery.JobDiscoveryProvider.DiscoveryException;
import com.careerpilot.job.imports.JobImportService;
import com.careerpilot.profile.EmploymentType;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Job Discovery: yapılandırılmış resmî/açık kaynaktan arama; sonuçlar yalnızca kullanıcı "Save to My Jobs" deyince
 * kaydedilir ve asla otomatik analiz/başvuru oluşturmaz. İlan verisi uydurulmaz; kaynak çıktısı olduğu gibi saklanır.
 */
@Service
public class JobDiscoveryService {

    private static final int MAX_RESULTS = 30;

    private final JobDiscoveryProvider provider;
    private final JobPostingService jobPostingService;
    private final JobPostingRepository jobPostingRepository;
    private final CurrentUser currentUser;
    private final boolean enabled;

    public JobDiscoveryService(JobDiscoveryProvider provider, JobPostingService jobPostingService,
            JobPostingRepository jobPostingRepository, CurrentUser currentUser,
            @Value("${app.job-discovery.enabled:true}") boolean enabled) {
        this.provider = provider;
        this.jobPostingService = jobPostingService;
        this.jobPostingRepository = jobPostingRepository;
        this.currentUser = currentUser;
        this.enabled = enabled;
    }

    public record Status(boolean enabled, String provider, String note) {
    }

    public record Result(DiscoveredJob job, boolean alreadySaved) {
    }

    public Status status() {
        return new Status(enabled, provider.name(),
                "LinkedIn is not a supported source: it offers no public job-search API and restricts scraping. "
                        + "Paste a LinkedIn posting into Smart Import instead.");
    }

    @Transactional(readOnly = true)
    public List<Result> search(String keyword, String location, WorkMode workMode) {
        if (!enabled) {
            throw new BadRequestException("Job discovery is disabled (app.job-discovery.enabled=false).");
        }
        List<DiscoveredJob> all;
        try {
            all = provider.fetch();
        } catch (DiscoveryException ex) {
            throw new com.careerpilot.common.UpstreamUnavailableException(ex.getMessage());
        }
        List<JobPosting> saved = jobPostingRepository.search(currentUser.id(), null, null, null, Pageable.unpaged()).getContent();
        String kw = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        String loc = location == null ? "" : location.trim().toLowerCase(Locale.ROOT);
        return all.stream()
                .filter(j -> kw.isEmpty() || contains(j.title(), kw) || contains(j.description(), kw)
                        || j.tags().stream().anyMatch(t -> contains(t, kw)))
                .filter(j -> loc.isEmpty() || contains(j.location(), loc))
                .filter(j -> workMode == null || (workMode == WorkMode.REMOTE) == Boolean.TRUE.equals(j.remote()))
                .limit(MAX_RESULTS)
                .map(j -> new Result(j, isSaved(saved, j)))
                .toList();
    }

    @Transactional
    public JobPostingResponse save(DiscoveredJob job) {
        if (job.title() == null || job.company() == null || job.description() == null || job.description().isBlank()) {
            throw new BadRequestException("The discovered job has no company, title or description to save.");
        }
        if (isSaved(jobPostingRepository.search(currentUser.id(), null, null, null, Pageable.unpaged()).getContent(), job)) {
            throw new BadRequestException("This job is already in My Jobs.");
        }
        EmploymentType type = null;
        if (job.employmentType() != null) {
            try {
                type = EmploymentType.valueOf(job.employmentType().toUpperCase(Locale.ROOT).replaceAll("[^A-Z]+", "_"));
            } catch (IllegalArgumentException ignored) {
                // kaynak tipi tanınmıyorsa boş bırakılır (uydurulmaz)
            }
        }
        JobPostingRequest request = new JobPostingRequest(trim(job.company(), 150), trim(job.title(), 150), null,
                trim(job.location(), 150), job.remote() == null ? null : (job.remote() ? WorkMode.REMOTE : null),
                trim(job.url(), 500), job.description(), null, null, type, null, job.tags(), provider.name());
        return jobPostingService.create(request, ImportOrigin.DISCOVERY, trim(job.externalId(), 200));
    }

    private boolean isSaved(List<JobPosting> saved, DiscoveredJob j) {
        String urlKey = j.url() == null ? null : JobImportService.normalizeUrl(j.url());
        return saved.stream().anyMatch(s -> (j.externalId() != null && j.externalId().equals(s.getExternalId()))
                || (urlKey != null && s.getUrl() != null && JobImportService.normalizeUrl(s.getUrl()).equals(urlKey)));
    }

    private boolean contains(String value, String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    private String trim(String v, int max) {
        return v == null ? null : v.length() <= max ? v : v.substring(0, max);
    }
}
