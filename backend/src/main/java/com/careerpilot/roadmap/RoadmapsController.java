package com.careerpilot.roadmap;

import com.careerpilot.roadmap.dto.RegenerateRequest;
import com.careerpilot.roadmap.dto.RoadmapParamsRequest;
import com.careerpilot.roadmap.dto.RoadmapResponse;
import com.careerpilot.roadmap.dto.RoadmapSummaryResponse;
import com.careerpilot.roadmap.dto.RoadmapUpdateRequest;
import com.careerpilot.roadmap.dto.SkillTargetRequest;
import com.careerpilot.roadmap.dto.TaskCreateRequest;
import com.careerpilot.roadmap.dto.TaskUpdateRequest;
import com.careerpilot.roadmap.dto.TopicRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Roadmap geçmişi, manuel/AI oluşturma ve konu/görev/yetkinlik düzenleme (Sprint 6). */
@RestController
@RequestMapping("/api/roadmaps")
public class RoadmapsController {

    private final RoadmapManagementService management;
    private final RoadmapService roadmapService;

    public RoadmapsController(RoadmapManagementService management, RoadmapService roadmapService) {
        this.management = management;
        this.roadmapService = roadmapService;
    }

    @GetMapping
    public List<RoadmapSummaryResponse> list(@RequestParam(required = false) RoadmapLifecycle lifecycle) {
        return management.list(lifecycle);
    }

    @GetMapping("/{id}")
    public RoadmapResponse get(@PathVariable Long id) {
        return management.get(id);
    }

    @PostMapping
    public ResponseEntity<RoadmapResponse> createManual(@Valid @RequestBody RoadmapParamsRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(management.createManual(request));
    }

    @PostMapping("/generate")
    public ResponseEntity<RoadmapResponse> generate(
            @Valid @RequestBody RoadmapParamsRequest request, @RequestParam(defaultValue = "false") boolean force) {
        return ResponseEntity.status(HttpStatus.CREATED).body(roadmapService.generate(request, force));
    }

    @PostMapping("/{id}/regenerate")
    public RoadmapResponse regenerate(@PathVariable Long id, @RequestBody RegenerateRequest request) {
        return roadmapService.regenerate(id, request.confirmReplaceUntouched());
    }

    @PatchMapping("/{id}")
    public RoadmapResponse update(@PathVariable Long id, @Valid @RequestBody RoadmapUpdateRequest request) {
        return management.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        management.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/skills")
    public RoadmapResponse addSkill(@PathVariable Long id, @Valid @RequestBody SkillTargetRequest request) {
        return management.addSkillTarget(id, request);
    }

    @DeleteMapping("/{id}/skills/{targetId}")
    public RoadmapResponse removeSkill(@PathVariable Long id, @PathVariable Long targetId) {
        return management.removeSkillTarget(id, targetId);
    }

    @PostMapping("/{id}/topics")
    public RoadmapResponse addTopic(@PathVariable Long id, @Valid @RequestBody TopicRequest request) {
        return management.addTopic(id, request);
    }

    @PatchMapping("/topics/{topicId}")
    public RoadmapResponse updateTopic(@PathVariable Long topicId, @Valid @RequestBody TopicRequest request) {
        return management.updateTopic(topicId, request);
    }

    @DeleteMapping("/topics/{topicId}")
    public RoadmapResponse deleteTopic(@PathVariable Long topicId) {
        return management.deleteTopic(topicId);
    }

    @PostMapping("/{id}/tasks")
    public RoadmapResponse addTask(@PathVariable Long id, @Valid @RequestBody TaskCreateRequest request) {
        return management.addTask(id, request);
    }

    @PatchMapping("/tasks/{taskId}")
    public RoadmapResponse updateTask(@PathVariable Long taskId, @Valid @RequestBody TaskUpdateRequest request) {
        return management.updateTask(taskId, request);
    }

    @DeleteMapping("/tasks/{taskId}")
    public RoadmapResponse deleteTask(@PathVariable Long taskId) {
        return management.deleteTask(taskId);
    }
}
