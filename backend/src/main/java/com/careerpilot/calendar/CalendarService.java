package com.careerpilot.calendar;

import com.careerpilot.calendar.dto.CalendarEntry;
import com.careerpilot.calendar.dto.CalendarEntry.Link;
import com.careerpilot.calendar.dto.CalendarEntry.LinkType;
import com.careerpilot.calendar.dto.CalendarEntry.Source;
import com.careerpilot.calendar.dto.CalendarEventRequest;
import com.careerpilot.calendar.dto.CalendarEventResponse;
import com.careerpilot.common.BadRequestException;
import com.careerpilot.common.ResourceNotFoundException;
import com.careerpilot.job.ApplicationRepository;
import com.careerpilot.job.JobPosting;
import com.careerpilot.job.JobPostingRepository;
import com.careerpilot.job.StatusEvent;
import com.careerpilot.job.StatusEventRepository;
import com.careerpilot.network.ContactRepository;
import com.careerpilot.network.FollowUpService;
import com.careerpilot.profile.LearningStatus;
import com.careerpilot.profile.Skill;
import com.careerpilot.profile.SkillRepository;
import com.careerpilot.roadmap.ActiveRoadmapProvider;
import com.careerpilot.roadmap.RoadmapTask;
import com.careerpilot.roadmap.RoadmapTaskRepository;
import com.careerpilot.roadmap.RoadmapTaskStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Career Calendar. Otomatik etkinlikler HİÇBİR YERE KOPYALANMAZ: her istekte kaynak modüllerden
 * (ilan son tarihi, planlanan mülakat, network takibi, öğrenme hedefi/roadmap görevi) okunur;
 * bu yüzden kaynak kayıt değiştiğinde veya silindiğinde takvim kendiliğinden doğru olur ve aynı
 * olay ikinci kez üretilemez. Yalnızca kullanıcının elle girdiği etkinlikler {@code calendar_event}'te durur.
 *
 * <p>Gün sınırları {@link Clock}'un saat diliminde (Europe/Istanbul) belirlenir; yalnızca anı olan
 * veri (mülakat {@code Instant}) bu dilimle yerel güne çevrilir, saf tarih alanları olduğu gibi kalır.
 */
@Service
public class CalendarService {

    static final long MAX_RANGE_DAYS = 366;
    private static final int UPCOMING_WINDOW_DAYS = 60;

    private final CalendarEventRepository calendarEventRepository;
    private final JobPostingRepository jobPostingRepository;
    private final ApplicationRepository applicationRepository;
    private final StatusEventRepository statusEventRepository;
    private final ContactRepository contactRepository;
    private final FollowUpService followUpService;
    private final SkillRepository skillRepository;
    private final RoadmapTaskRepository roadmapTaskRepository;
    private final com.careerpilot.common.CurrentUser currentUser;
    private final ActiveRoadmapProvider activeRoadmapProvider;
    private final com.careerpilot.profile.ProfileService profileService;
    private final Clock clock;

    public CalendarService(
            CalendarEventRepository calendarEventRepository,
            JobPostingRepository jobPostingRepository,
            ApplicationRepository applicationRepository,
            StatusEventRepository statusEventRepository,
            ContactRepository contactRepository,
            FollowUpService followUpService,
            SkillRepository skillRepository,
            RoadmapTaskRepository roadmapTaskRepository,
            ActiveRoadmapProvider activeRoadmapProvider,
            com.careerpilot.common.CurrentUser currentUser,
            com.careerpilot.profile.ProfileService profileService,
            Clock clock) {
        this.currentUser = currentUser;
        this.profileService = profileService;
        this.calendarEventRepository = calendarEventRepository;
        this.jobPostingRepository = jobPostingRepository;
        this.applicationRepository = applicationRepository;
        this.statusEventRepository = statusEventRepository;
        this.contactRepository = contactRepository;
        this.followUpService = followUpService;
        this.skillRepository = skillRepository;
        this.roadmapTaskRepository = roadmapTaskRepository;
        this.activeRoadmapProvider = activeRoadmapProvider;
        this.clock = clock;
    }

    public ZoneId zone() {
        return clock.getZone();
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    // ------------------------------------------------------------------ feed

    /** [from, to] (iki uç dahil) aralığındaki tüm etkinlikler; {@code types} boş/null ise hepsi. */
    @Transactional(readOnly = true)
    public List<CalendarEntry> getEntries(LocalDate from, LocalDate to, Set<CalendarEventType> types) {
        validateRange(from, to);
        Set<CalendarEventType> wanted = (types == null || types.isEmpty())
                ? EnumSet.allOf(CalendarEventType.class)
                : EnumSet.copyOf(types);

        List<CalendarEntry> entries = new ArrayList<>();
        entries.addAll(manualEntries(from, to));
        if (wanted.contains(CalendarEventType.APPLICATION_DEADLINE)) {
            entries.addAll(deadlineEntries(from, to));
        }
        if (wanted.contains(CalendarEventType.INTERVIEW)) {
            entries.addAll(interviewEntries(from, to));
        }
        if (wanted.contains(CalendarEventType.NETWORK_FOLLOW_UP)) {
            entries.addAll(followUpEntries(from, to));
        }
        if (wanted.contains(CalendarEventType.LEARNING_DEADLINE)) {
            entries.addAll(learningEntries(from, to));
        }
        return entries.stream()
                .filter(e -> wanted.contains(e.type()))
                .sorted(ENTRY_ORDER)
                .toList();
    }

    /** Bugünden itibaren yaklaşan, tamamlanmamış etkinlikler. */
    @Transactional(readOnly = true)
    public List<CalendarEntry> getUpcoming(int limit) {
        LocalDate today = today();
        return getEntries(today, today.plusDays(UPCOMING_WINDOW_DAYS), null).stream()
                .filter(e -> !Boolean.TRUE.equals(e.completed()))
                .limit(limit)
                .toList();
    }

    private static final Comparator<CalendarEntry> ENTRY_ORDER = Comparator.comparing(CalendarEntry::date)
            .thenComparing(CalendarEntry::time, Comparator.nullsFirst(Comparator.naturalOrder()))
            .thenComparing(CalendarEntry::type)
            .thenComparing(CalendarEntry::id);

    private List<CalendarEntry> manualEntries(LocalDate from, LocalDate to) {
        return calendarEventRepository.findBetween(currentUser.id(), from, to).stream()
                .map(e -> new CalendarEntry(
                        "manual-" + e.getId(),
                        Source.MANUAL,
                        e.getEventType(),
                        e.getTitle(),
                        e.getEventDate(),
                        e.getEventTime(),
                        e.getNotes(),
                        null,
                        manualLink(e),
                        e.getId()))
                .toList();
    }

    private Link manualLink(CalendarEvent event) {
        if (event.getJobPosting() != null) {
            return jobLink(event.getJobPosting());
        }
        if (event.getContact() != null) {
            return new Link(LinkType.CONTACT, event.getContact().getId(), event.getContact().getFullName());
        }
        return null;
    }

    private List<CalendarEntry> deadlineEntries(LocalDate from, LocalDate to) {
        List<JobPosting> postings = jobPostingRepository.findByOwnerIdAndDraftFalseAndDeadlineBetweenOrderByDeadlineAscIdAsc(currentUser.id(), from, to);
        if (postings.isEmpty()) {
            return List.of();
        }
        Set<Long> applied = Set.copyOf(applicationRepository.findSubmittedJobPostingIds(
                postings.stream().map(JobPosting::getId).toList()));
        return postings.stream()
                .map(j -> new CalendarEntry(
                        "deadline-" + j.getId(),
                        Source.AUTOMATIC,
                        CalendarEventType.APPLICATION_DEADLINE,
                        "Deadline: " + j.getCompany() + " — " + j.getPosition(),
                        j.getDeadline(),
                        null,
                        null,
                        applied.contains(j.getId()),
                        jobLink(j),
                        null))
                .toList();
    }

    private List<CalendarEntry> interviewEntries(LocalDate from, LocalDate to) {
        Instant start = from.atStartOfDay(zone()).toInstant();
        Instant end = to.plusDays(1).atStartOfDay(zone()).toInstant();
        List<CalendarEntry> entries = new ArrayList<>();
        for (StatusEvent event : statusEventRepository.findInterviewsScheduledBetween(currentUser.id(), start, end)) {
            ZonedDateTime local = event.getScheduledAt().atZone(zone());
            JobPosting job = event.getApplication().getJobPosting();
            entries.add(new CalendarEntry(
                    "interview-" + event.getId(),
                    Source.AUTOMATIC,
                    CalendarEventType.INTERVIEW,
                    "Interview: " + job.getCompany() + " — " + job.getPosition(),
                    local.toLocalDate(),
                    local.toLocalTime().withSecond(0).withNano(0),
                    event.getNotes(),
                    null,
                    jobLink(job),
                    null));
        }
        return entries;
    }

    private List<CalendarEntry> followUpEntries(LocalDate from, LocalDate to) {
        return followUpService.between(from, to).stream()
                .map(f -> new CalendarEntry(
                        "followup-" + f.interactionId(),
                        Source.AUTOMATIC,
                        CalendarEventType.NETWORK_FOLLOW_UP,
                        "Follow up: " + f.contactName() + (f.company() != null ? " (" + f.company() + ")" : ""),
                        f.followUpDate(),
                        null,
                        null,
                        f.completed(),
                        new Link(LinkType.CONTACT, f.contactId(), f.contactName()),
                        null))
                .toList();
    }

    private List<CalendarEntry> learningEntries(LocalDate from, LocalDate to) {
        List<CalendarEntry> entries = new ArrayList<>();
        Long profileId = profileService.findProfile().map(com.careerpilot.profile.UserProfile::getId).orElse(-1L);
        for (Skill skill : skillRepository.findByUserProfileIdAndLearningGoalActiveTrueAndTargetDateBetweenOrderByTargetDateAscIdAsc(profileId, from, to)) {
            entries.add(new CalendarEntry(
                    "skill-" + skill.getId(),
                    Source.AUTOMATIC,
                    CalendarEventType.LEARNING_DEADLINE,
                    "Learning goal: " + skill.getName(),
                    skill.getTargetDate(),
                    null,
                    skill.getLearningGoal(),
                    skill.getLearningStatus() == LearningStatus.COMPLETED,
                    new Link(LinkType.LEARNING, skill.getId(), skill.getName()),
                    null));
        }
        // Roadmap görevleri: yalnızca AKTİF (en son başarılı) roadmap'in görevleri; eski sürümler gösterilmez.
        activeRoadmapProvider.find().ifPresent(roadmap -> {
            for (RoadmapTask task : roadmapTaskRepository.findDueBetween(roadmap.getId(), from, to)) {
                entries.add(new CalendarEntry(
                        "task-" + task.getId(),
                        Source.AUTOMATIC,
                        CalendarEventType.LEARNING_DEADLINE,
                        "Roadmap task: " + task.getTopic(),
                        task.getDueDate(),
                        null,
                        null,
                        task.getStatus() == RoadmapTaskStatus.DONE,
                        new Link(LinkType.LEARNING, null, task.getTopic()),
                        null));
            }
        });
        return entries;
    }

    private Link jobLink(JobPosting job) {
        return new Link(LinkType.JOB, job.getId(), job.getCompany() + " — " + job.getPosition());
    }

    private void validateRange(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw new BadRequestException("from and to are required");
        }
        if (to.isBefore(from)) {
            throw new BadRequestException("to must not be before from");
        }
        if (from.plusDays(MAX_RANGE_DAYS).isBefore(to)) {
            throw new BadRequestException("Date range must not exceed " + MAX_RANGE_DAYS + " days");
        }
    }

    // ------------------------------------------------------- manual event CRUD

    @Transactional(readOnly = true)
    public CalendarEventResponse getManual(Long id) {
        return CalendarEventResponse.from(findOrThrow(id));
    }

    @Transactional
    public CalendarEventResponse create(CalendarEventRequest request) {
        CalendarEvent event = new CalendarEvent();
        event.setOwnerId(currentUser.id());
        apply(event, request);
        CalendarEvent saved = calendarEventRepository.save(event);
        return CalendarEventResponse.from(saved);
    }

    @Transactional
    public CalendarEventResponse update(Long id, CalendarEventRequest request) {
        CalendarEvent event = findOrThrow(id);
        apply(event, request);
        return CalendarEventResponse.from(event);
    }

    @Transactional
    public void delete(Long id) {
        calendarEventRepository.delete(findOrThrow(id));
    }

    private CalendarEvent findOrThrow(Long id) {
        return calendarEventRepository.findDetailedById(id, currentUser.id())
                .orElseThrow(() -> new ResourceNotFoundException("Calendar event not found: " + id));
    }

    private void apply(CalendarEvent event, CalendarEventRequest request) {
        event.setTitle(request.title().trim());
        event.setEventType(request.eventType());
        event.setEventDate(request.date());
        LocalTime time = request.time();
        event.setEventTime(time);
        event.setNotes(request.description());
        event.setJobPosting(request.jobPostingId() == null ? null : jobPostingRepository.findByIdAndOwnerId(request.jobPostingId(), currentUser.id())
                .orElseThrow(() -> new BadRequestException("Job posting not found: " + request.jobPostingId())));
        event.setContact(request.contactId() == null ? null : contactRepository.findByIdAndOwnerId(request.contactId(), currentUser.id())
                .orElseThrow(() -> new BadRequestException("Contact not found: " + request.contactId())));
    }
}
