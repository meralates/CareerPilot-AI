package com.careerpilot.job;

import com.careerpilot.common.BadRequestException;
import com.careerpilot.common.ResourceNotFoundException;
import com.careerpilot.job.dto.ApplicationRequest;
import com.careerpilot.job.dto.ApplicationResponse;
import com.careerpilot.job.dto.InterviewScheduleRequest;
import com.careerpilot.job.dto.StatusChangeRequest;
import com.careerpilot.job.dto.StatusEventResponse;
import com.careerpilot.network.Contact;
import com.careerpilot.network.ContactRepository;
import com.careerpilot.profile.Resume;
import com.careerpilot.profile.ResumeRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Durum geçişleri zorunlu bir sıraya bağlı değildir (bkz. proje dokümanı FR-03) — herhangi
 * bir durumdan herhangi bir duruma geçilebilir. Her geçiş, {@link StatusEvent} olarak
 * tarihli geçmişe eklenir; hiçbir zaman üzerine yazılmaz.
 */
@Service
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final StatusEventRepository statusEventRepository;
    private final JobPostingService jobPostingService;
    private final ResumeRepository resumeRepository;
    private final ContactRepository contactRepository;
    private final com.careerpilot.common.CurrentUser currentUser;
    private final com.careerpilot.profile.ProfileService profileService;

    public ApplicationService(
            ApplicationRepository applicationRepository,
            StatusEventRepository statusEventRepository,
            JobPostingService jobPostingService,
            ResumeRepository resumeRepository,
            ContactRepository contactRepository,
            com.careerpilot.common.CurrentUser currentUser,
            com.careerpilot.profile.ProfileService profileService) {
        this.currentUser = currentUser;
        this.profileService = profileService;
        this.applicationRepository = applicationRepository;
        this.statusEventRepository = statusEventRepository;
        this.jobPostingService = jobPostingService;
        this.resumeRepository = resumeRepository;
        this.contactRepository = contactRepository;
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> list(Long jobPostingId) {
        List<Application> applications = jobPostingId != null
                ? applicationRepository.findByJobPostingIdOrderByCreatedAtDesc(
                        jobPostingService.findOrThrow(jobPostingId).getId())
                : applicationRepository.findAllOwned(currentUser.id());
        return applications.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ApplicationResponse get(Long id) {
        return toResponse(findOrThrow(id));
    }

    @Transactional
    public ApplicationResponse create(ApplicationRequest request) {
        Application application = new Application();
        application.setJobPosting(jobPostingService.findOrThrow(request.jobPostingId()));
        applyEditableFields(application, request);
        application.setStatus(request.status());
        Application saved = applicationRepository.save(application);
        recordStatusEvent(saved, request.status(), "Application created", ResponseSource.USER_UPDATE, null);
        return toResponse(saved);
    }

    /**
     * CV, referans, kaynak, başvuru tarihi ve notlar sonradan düzenlenebilir — ancak durum
     * burada asla değiştirilmez: her durum değişikliği yalnızca {@link #changeStatus} üzerinden,
     * tarihli bir {@link StatusEvent} ile birlikte yapılır. Aksi halde geçmişte karşılığı
     * olmayan, "kanıtsız" bir durum görünür hale gelirdi.
     */
    @Transactional
    public ApplicationResponse update(Long id, ApplicationRequest request) {
        Application application = findOrThrow(id);
        applyEditableFields(application, request);
        return toResponse(application);
    }

    /** Durum değişikliği her zaman bu uç nokta üzerinden yapılır — geçmiş kaybolmaz. */
    @Transactional
    public ApplicationResponse changeStatus(Long id, StatusChangeRequest request) {
        if (request.scheduledAt() != null && request.status() != ApplicationStatus.INTERVIEW) {
            throw new BadRequestException("scheduledAt is only allowed for INTERVIEW status changes");
        }
        Application application = findOrThrow(id);
        application.setStatus(request.status());
        ResponseSource source = request.responseSource() != null ? request.responseSource() : ResponseSource.USER_UPDATE;
        recordStatusEvent(application, request.status(), request.notes(), source, request.scheduledAt());
        return toResponse(application);
    }

    /**
     * Şirketin belirttiği ret gerekçesi ve geri bildirimi (isteğe bağlı). Gerekçe yalnızca REJECTED durumundaki
     * başvurulara yazılabilir; sistem hiçbir zaman kendi başına gerekçe atamaz.
     */
    @Transactional
    public ApplicationResponse updateFeedback(Long id, com.careerpilot.job.dto.ApplicationFeedbackRequest request) {
        Application application = findOrThrow(id);
        if (request.rejectionReason() != null && application.getStatus() != ApplicationStatus.REJECTED) {
            throw new BadRequestException("A rejection reason can only be recorded for REJECTED applications");
        }
        application.setRejectionReason(request.rejectionReason());
        application.setCompanyFeedback(request.companyFeedback() == null || request.companyFeedback().isBlank()
                ? null : request.companyFeedback().trim());
        return toResponse(application);
    }

    /** Mevcut bir INTERVIEW kaydının planlanan zamanını günceller; takvim query-time okuduğu için otomatik yansır. */
    @Transactional
    public ApplicationResponse scheduleInterview(Long applicationId, Long eventId, InterviewScheduleRequest request) {
        Application application = findOrThrow(applicationId);
        StatusEvent event = statusEventRepository.findById(eventId)
                .filter(e -> e.getApplication().getId().equals(application.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Status event not found: " + eventId));
        if (event.getStatus() != ApplicationStatus.INTERVIEW) {
            throw new BadRequestException("Only INTERVIEW status events can be scheduled");
        }
        event.setScheduledAt(request.scheduledAt());
        return toResponse(application);
    }

    @Transactional
    public void delete(Long id) {
        Application application = findOrThrow(id);
        applicationRepository.delete(application);
    }

    private Application findOrThrow(Long id) {
        return applicationRepository.findByIdAndJobPostingOwnerId(id, currentUser.id())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found: " + id));
    }

    private void applyEditableFields(Application application, ApplicationRequest request) {
        if (request.resumeId() != null) {
            Resume resume = resumeRepository
                    .findByIdAndUserProfileId(request.resumeId(), profileService.getOrCreateProfile().getId())
                    .orElseThrow(() -> new BadRequestException("Resume not found: " + request.resumeId()));
            application.setResume(resume);
        } else {
            application.setResume(null);
        }

        if (request.referralContactId() != null) {
            Contact contact = contactRepository
                    .findByIdAndOwnerId(request.referralContactId(), currentUser.id())
                    .orElseThrow(() -> new BadRequestException("Contact not found: " + request.referralContactId()));
            application.setReferralContact(contact);
        } else {
            application.setReferralContact(null);
        }

        application.setSource(request.source());
        application.setAppliedDate(request.appliedDate());
        application.setNotes(request.notes());
    }

    private void recordStatusEvent(
            Application application,
            ApplicationStatus status,
            String notes,
            ResponseSource responseSource,
            Instant scheduledAt) {
        StatusEvent event = new StatusEvent();
        event.setApplication(application);
        event.setStatus(status);
        event.setEventAt(Instant.now());
        event.setNotes(notes);
        event.setResponseSource(responseSource);
        event.setScheduledAt(scheduledAt);
        statusEventRepository.save(event);
    }

    private ApplicationResponse toResponse(Application application) {
        List<StatusEventResponse> history = statusEventRepository
                .findByApplicationIdOrderByEventAtAsc(application.getId())
                .stream()
                .map(StatusEventResponse::from)
                .toList();
        return ApplicationResponse.from(application, history);
    }
}
