package com.careerpilot.roadmap;

import com.careerpilot.roadmap.dto.RoadmapGenerateRequest;
import com.careerpilot.roadmap.dto.RoadmapResponse;
import com.careerpilot.roadmap.dto.TaskStatusUpdateRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Sprint 3D uyumlu uç noktalar (en son roadmap, varsayılan 6 aylık AI üretimi). Yeni akış: {@code /api/roadmaps}. */
@RestController
@RequestMapping("/api/roadmap")
public class RoadmapController {

    private final RoadmapService roadmapService;

    public RoadmapController(RoadmapService roadmapService) {
        this.roadmapService = roadmapService;
    }

    @PostMapping
    public RoadmapResponse generate(
            @RequestBody(required = false) RoadmapGenerateRequest request,
            @RequestParam(defaultValue = "false") boolean force) {
        var ids = request == null ? java.util.List.<Long>of() : request.jobPostingIdsOrEmpty();
        return roadmapService.generateDefault(ids, force);
    }

    @GetMapping
    public RoadmapResponse getLatest() {
        return roadmapService.getLatest();
    }

    @PatchMapping("/tasks/{taskId}/status")
    public RoadmapResponse updateTaskStatus(@PathVariable Long taskId, @Valid @RequestBody TaskStatusUpdateRequest request) {
        return roadmapService.updateTaskStatus(taskId, request.status());
    }
}
