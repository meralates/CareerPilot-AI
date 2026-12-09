package com.careerpilot.job;

import com.careerpilot.network.ContactRepository;
import com.careerpilot.network.dto.ContactResponse;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * İlan detayında aynı şirkette kayıtlı network bağlantılarını gösterir (FR-05).
 * job modülü network'e bağımlıdır; tersi yönde bir bağımlılık yoktur (bkz. CLAUDE.md).
 */
@Service
public class JobPostingContactsService {

    private final JobPostingService jobPostingService;
    private final ContactRepository contactRepository;
    private final com.careerpilot.common.CurrentUser currentUser;

    public JobPostingContactsService(JobPostingService jobPostingService, ContactRepository contactRepository,
            com.careerpilot.common.CurrentUser currentUser) {
        this.currentUser = currentUser;
        this.jobPostingService = jobPostingService;
        this.contactRepository = contactRepository;
    }

    @Transactional(readOnly = true)
    public List<ContactResponse> findContactsAtSameCompany(Long jobPostingId) {
        JobPosting jobPosting = jobPostingService.findOrThrow(jobPostingId);
        return contactRepository.findByOwnerIdAndCompanyIgnoreCaseOrderByFullNameAsc(currentUser.id(), jobPosting.getCompany()).stream()
                .map(ContactResponse::from)
                .toList();
    }
}
