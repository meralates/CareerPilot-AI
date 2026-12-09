package com.careerpilot.roadmap;

import com.careerpilot.analysis.AnalysisStatus;
import com.careerpilot.common.BadRequestException;
import com.careerpilot.common.ResourceNotFoundException;
import com.careerpilot.profile.ProfileService;
import com.careerpilot.profile.Skill;
import com.careerpilot.profile.SkillRepository;
import com.careerpilot.profile.UserProfile;
import com.careerpilot.roadmap.dto.RoadmapParamsRequest;
import com.careerpilot.roadmap.dto.RoadmapResponse;
import com.careerpilot.roadmap.dto.RoadmapSummaryResponse;
import com.careerpilot.roadmap.dto.RoadmapUpdateRequest;
import com.careerpilot.roadmap.dto.SkillTargetRequest;
import com.careerpilot.roadmap.dto.TaskCreateRequest;
import com.careerpilot.roadmap.dto.TaskUpdateRequest;
import com.careerpilot.roadmap.dto.TopicRequest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Roadmap geçmişi + elle oluşturma + konu/görev/yetkinlik düzenleme (Sprint 6). Her sorgu giriş yapmış
 * kullanıcının profiline göre filtrelenir; başkasının kaydı 404 döner. AI kullanmaz.
 */
@Service
public class RoadmapManagementService {

    private static final int MAX_WEEK_IN_MONTH = 5;

    private final RoadmapRepository roadmapRepository;
    private final RoadmapTaskRepository taskRepository;
    private final RoadmapTopicRepository topicRepository;
    private final RoadmapSkillTargetRepository skillTargetRepository;
    private final SkillRepository skillRepository;
    private final ProfileService profileService;
    private final RoadmapService roadmapService;
    private final RoadmapMapper mapper;

    public RoadmapManagementService(RoadmapRepository roadmapRepository, RoadmapTaskRepository taskRepository,
            RoadmapTopicRepository topicRepository, RoadmapSkillTargetRepository skillTargetRepository,
            SkillRepository skillRepository, ProfileService profileService, RoadmapService roadmapService,
            RoadmapMapper mapper) {
        this.roadmapRepository = roadmapRepository;
        this.taskRepository = taskRepository;
        this.topicRepository = topicRepository;
        this.skillTargetRepository = skillTargetRepository;
        this.skillRepository = skillRepository;
        this.profileService = profileService;
        this.roadmapService = roadmapService;
        this.mapper = mapper;
    }

    @Transactional
    public List<RoadmapSummaryResponse> list(RoadmapLifecycle lifecycle) {
        UserProfile profile = profileService.getOrCreateProfile();
        return roadmapRepository.findByUserProfileIdAndStatusOrderByCreatedAtDesc(profile.getId(), AnalysisStatus.SUCCESS)
                .stream()
                .filter(r -> lifecycle == null || r.getLifecycle() == lifecycle)
                .map(mapper::toSummary)
                .toList();
    }

    @Transactional
    public RoadmapResponse get(Long id) {
        Roadmap roadmap = findOwned(id);
        roadmapService.refreshOutdated(roadmap);
        return mapper.toResponse(roadmap);
    }

    @Transactional
    public RoadmapResponse createManual(RoadmapParamsRequest request) {
        UserProfile profile = profileService.getOrCreateProfile();
        Roadmap roadmap = new Roadmap();
        roadmap.setUserProfile(profile);
        roadmap.setTitle(request.title().trim());
        roadmap.setTargetRole(request.targetRole().trim());
        roadmap.setHorizonMonths(request.durationMonths());
        roadmap.setWeeklyStudyHours(request.weeklyStudyHours());
        roadmap.setStartDate(request.startDate());
        roadmap.setPersonalObjectives(blankToNull(request.personalObjectives()));
        roadmap.setOrigin(RoadmapOrigin.MANUAL);
        roadmap.setLifecycle(RoadmapLifecycle.ACTIVE);
        roadmap.setGeneratedAt(Instant.now());
        roadmap.setModelUsed("manual");
        roadmap.setPromptVersion("manual");
        roadmap.setCacheKey("manual-" + UUID.randomUUID());
        roadmap.setStatus(AnalysisStatus.SUCCESS);
        roadmap.setOutdated(false);
        roadmap.setSourceJobPostingIds(request.jobPostingIdsOrEmpty().isEmpty() ? null
                : request.jobPostingIdsOrEmpty().stream().distinct().sorted().map(String::valueOf)
                        .reduce((a, b) -> a + "," + b).orElse(null));
        roadmap = roadmapRepository.save(roadmap);
        for (SkillTargetRequest skill : request.skillsOrEmpty()) {
            addSkillTargetInternal(roadmap, profile, skill);
        }
        return mapper.toResponse(roadmap);
    }

    @Transactional
    public RoadmapResponse update(Long id, RoadmapUpdateRequest request) {
        Roadmap roadmap = findOwned(id);
        if (request.title() != null && !request.title().isBlank()) {
            roadmap.setTitle(request.title().trim());
        }
        if (request.targetRole() != null && !request.targetRole().isBlank()) {
            roadmap.setTargetRole(request.targetRole().trim());
        }
        if (request.weeklyStudyHours() != null) {
            roadmap.setWeeklyStudyHours(request.weeklyStudyHours());
        }
        if (request.startDate() != null) {
            roadmap.setStartDate(request.startDate());
        }
        if (request.personalObjectives() != null) {
            roadmap.setPersonalObjectives(blankToNull(request.personalObjectives()));
        }
        if (request.lifecycle() != null) {
            roadmap.setLifecycle(request.lifecycle());
        }
        return mapper.toResponse(roadmapRepository.save(roadmap));
    }

    @Transactional
    public void delete(Long id) {
        roadmapRepository.delete(findOwned(id));
    }

    // ------------------------------------------------------------------ skill targets

    @Transactional
    public RoadmapResponse addSkillTarget(Long roadmapId, SkillTargetRequest request) {
        Roadmap roadmap = findOwned(roadmapId);
        addSkillTargetInternal(roadmap, profileService.getOrCreateProfile(), request);
        return mapper.toResponse(roadmap);
    }

    @Transactional
    public RoadmapResponse removeSkillTarget(Long roadmapId, Long targetId) {
        Roadmap roadmap = findOwned(roadmapId);
        skillTargetRepository.delete(skillTargetRepository.findByIdAndRoadmapId(targetId, roadmap.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Skill target not found: " + targetId)));
        return mapper.toResponse(roadmap);
    }

    private void addSkillTargetInternal(Roadmap roadmap, UserProfile profile, SkillTargetRequest request) {
        Skill skill = null;
        String name;
        if (request.skillId() != null) {
            skill = skillRepository.findById(request.skillId())
                    .filter(s -> s.getUserProfile().getId().equals(profile.getId()))
                    .orElseThrow(() -> new BadRequestException("Skill not found: " + request.skillId()));
            name = skill.getName();
        } else if (request.skillName() != null && !request.skillName().isBlank()) {
            name = request.skillName().trim();
            skill = skillRepository.findByUserProfileIdOrderByNameAsc(profile.getId()).stream()
                    .filter(s -> s.getName().equalsIgnoreCase(name)).findFirst().orElse(null);
        } else {
            throw new BadRequestException("A skill target needs a skillId or a skillName.");
        }
        final String finalName = name;
        boolean exists = skillTargetRepository.findByRoadmapIdOrderByIdAsc(roadmap.getId()).stream()
                .anyMatch(t -> t.getSkillName().equalsIgnoreCase(finalName));
        if (exists) {
            return;
        }
        RoadmapSkillTarget target = new RoadmapSkillTarget();
        target.setRoadmap(roadmap);
        target.setSkill(skill);
        target.setSkillName(name);
        target.setDesiredLevel(request.desiredLevel() != null ? request.desiredLevel()
                : (skill != null && skill.getTargetLevel() >= 1 ? skill.getTargetLevel() : null));
        skillTargetRepository.save(target);
    }

    // ------------------------------------------------------------------ topics

    @Transactional
    public RoadmapResponse addTopic(Long roadmapId, TopicRequest request) {
        Roadmap roadmap = findOwned(roadmapId);
        RoadmapTopic topic = new RoadmapTopic();
        topic.setRoadmap(roadmap);
        topic.setMonthIndex(requireMonth(roadmap, request.monthIndex() == null ? 1 : request.monthIndex()));
        applyTopic(topic, request);
        topicRepository.save(topic);
        return mapper.toResponse(roadmap);
    }

    @Transactional
    public RoadmapResponse updateTopic(Long topicId, TopicRequest request) {
        RoadmapTopic topic = findOwnedTopic(topicId);
        if (request.monthIndex() != null) {
            topic.setMonthIndex(requireMonth(topic.getRoadmap(), request.monthIndex()));
        }
        applyTopic(topic, request);
        topic.setOrigin(RoadmapOrigin.MANUAL); // kullanıcı düzenledi: AI yeniden üretimi silmez
        return mapper.toResponse(topic.getRoadmap());
    }

    /** Konu silinince görevleri silinmez; konusuz (gruplanmamış) kalır. */
    @Transactional
    public RoadmapResponse deleteTopic(Long topicId) {
        RoadmapTopic topic = findOwnedTopic(topicId);
        Roadmap roadmap = topic.getRoadmap();
        taskRepository.detachTopic(topic.getId());
        topicRepository.delete(topic);
        topicRepository.flush();
        return mapper.toResponse(roadmap);
    }

    private void applyTopic(RoadmapTopic topic, TopicRequest request) {
        topic.setTitle(request.title().trim());
        topic.setDescription(blankToNull(request.description()));
        if (request.priority() != null) {
            topic.setPriority(request.priority());
        }
    }

    // ------------------------------------------------------------------ tasks

    @Transactional
    public RoadmapResponse addTask(Long roadmapId, TaskCreateRequest request) {
        Roadmap roadmap = findOwned(roadmapId);
        UserProfile profile = profileService.getOrCreateProfile();
        RoadmapTask task = new RoadmapTask();
        task.setRoadmap(roadmap);
        task.setMonthIndex(requireMonth(roadmap, request.monthIndex()));
        task.setTopic(request.title().trim());
        task.setStatus(RoadmapTaskStatus.PENDING);
        task.setOrigin(RoadmapOrigin.MANUAL);
        task.setUserModified(true);
        task.setWeekIndex(request.weekIndex());
        task.setPriority(request.priority() != null ? request.priority() : TaskPriority.MEDIUM);
        task.setNotes(blankToNull(request.notes()));
        task.setDueDate(request.dueDate() != null ? request.dueDate()
                : RoadmapDates.dueDate(roadmap.getStartDate(), request.monthIndex(), request.weekIndex()));
        if (request.topicId() != null) {
            task.setTopicGroup(topicOf(roadmap, request.topicId()));
        }
        if (request.skillName() != null && !request.skillName().isBlank()) {
            task.setLinkedSkill(skillRepository.findByUserProfileIdOrderByNameAsc(profile.getId()).stream()
                    .filter(s -> s.getName().equalsIgnoreCase(request.skillName().trim())).findFirst().orElse(null));
        }
        taskRepository.save(task);
        return mapper.toResponse(roadmap);
    }

    @Transactional
    public RoadmapResponse updateTask(Long taskId, TaskUpdateRequest request) {
        RoadmapTask task = findOwnedTask(taskId);
        Roadmap roadmap = task.getRoadmap();
        boolean moved = false;
        boolean edited = false;
        if (request.title() != null && !request.title().isBlank()) {
            task.setTopic(request.title().trim());
            edited = true;
        }
        if (request.monthIndex() != null && request.monthIndex() != task.getMonthIndex()) {
            task.setMonthIndex(requireMonth(roadmap, request.monthIndex()));
            moved = true;
            if (task.getTopicGroup() != null && task.getTopicGroup().getMonthIndex() != request.monthIndex()
                    && request.topicId() == null) {
                task.setTopicGroup(null); // konu başka ayda kaldı: görev gruplanmamış olur
            }
        }
        if (request.weekIndex() != null && !request.weekIndex().equals(task.getWeekIndex())) {
            task.setWeekIndex(request.weekIndex());
            moved = true;
        }
        if (request.dueDate() != null) {
            task.setDueDate(request.dueDate());
            edited = true;
        } else if (moved) {
            task.setDueDate(RoadmapDates.dueDate(roadmap.getStartDate(), task.getMonthIndex(), task.getWeekIndex()));
        }
        if (request.priority() != null) {
            task.setPriority(request.priority());
            edited = true;
        }
        if (request.notes() != null) {
            task.setNotes(blankToNull(request.notes()));
            edited = true;
        }
        if (Boolean.TRUE.equals(request.clearTopic())) {
            task.setTopicGroup(null);
            edited = true;
        } else if (request.topicId() != null) {
            task.setTopicGroup(topicOf(roadmap, request.topicId()));
            edited = true;
        }
        if (request.status() != null && request.status() != task.getStatus()) {
            task.setStatus(request.status());
            task.setCompletedAt(request.status() == RoadmapTaskStatus.DONE ? Instant.now() : null);
        }
        if (moved || edited) {
            task.setUserModified(true);
        }
        taskRepository.save(task);
        return mapper.toResponse(roadmap);
    }

    @Transactional
    public RoadmapResponse deleteTask(Long taskId) {
        RoadmapTask task = findOwnedTask(taskId);
        Roadmap roadmap = task.getRoadmap();
        taskRepository.delete(task);
        taskRepository.flush();
        return mapper.toResponse(roadmap);
    }

    // ------------------------------------------------------------------ lookups

    private Roadmap findOwned(Long id) {
        Long profileId = profileService.getOrCreateProfile().getId();
        return roadmapRepository.findByIdAndUserProfileIdAndStatus(id, profileId, AnalysisStatus.SUCCESS)
                .orElseThrow(() -> new ResourceNotFoundException("Roadmap not found: " + id));
    }

    private RoadmapTask findOwnedTask(Long id) {
        return taskRepository.findOwned(id, profileService.getOrCreateProfile().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Roadmap task not found: " + id));
    }

    private RoadmapTopic findOwnedTopic(Long id) {
        return topicRepository.findOwned(id, profileService.getOrCreateProfile().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Roadmap topic not found: " + id));
    }

    private RoadmapTopic topicOf(Roadmap roadmap, Long topicId) {
        RoadmapTopic topic = topicRepository.findById(topicId)
                .filter(t -> t.getRoadmap().getId().equals(roadmap.getId()))
                .orElseThrow(() -> new BadRequestException("Topic not found in this roadmap: " + topicId));
        return topic;
    }

    private int requireMonth(Roadmap roadmap, int monthIndex) {
        if (monthIndex < 1 || monthIndex > roadmap.getHorizonMonths()) {
            throw new BadRequestException("monthIndex must be between 1 and " + roadmap.getHorizonMonths());
        }
        return monthIndex;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
