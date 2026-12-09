package com.careerpilot.profile;

import com.careerpilot.profile.dto.SkillImportResult;
import com.careerpilot.profile.dto.LearningGoalRequest;
import com.careerpilot.profile.dto.SkillRequest;
import com.careerpilot.profile.dto.SkillResponse;
import jakarta.validation.Valid;
import java.util.List;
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
@RequestMapping("/api/skills")
public class SkillController {

    private final SkillService skillService;

    private final SkillImportService skillImportService;

    public SkillController(SkillService skillService, SkillImportService skillImportService) {
        this.skillService = skillService;
        this.skillImportService = skillImportService;
    }

    @GetMapping
    public List<SkillResponse> list(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Short currentLevel,
            @RequestParam(required = false) LearningStatus learningStatus) {
        return skillService.search(category, currentLevel, learningStatus);
    }

    @PostMapping
    public ResponseEntity<SkillResponse> create(@Valid @RequestBody SkillRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(skillService.create(request));
    }

    @PostMapping("/import")
    public SkillImportResult importSkills(@RequestBody ImportBody body,
            @RequestParam(defaultValue = "true") boolean preview) {
        return skillImportService.importSkills(body.json(), preview, body.rows());
    }

    public record ImportBody(String json, List<Integer> rows) {}

    @PutMapping("/{id}")
    public SkillResponse update(@PathVariable Long id, @Valid @RequestBody SkillRequest request) {
        return skillService.update(id, request);
    }

    @PutMapping("/{id}/learning-goal")
    public SkillResponse saveLearningGoal(@PathVariable Long id, @Valid @RequestBody LearningGoalRequest request) {
        return skillService.saveLearningGoal(id, request);
    }

    @DeleteMapping("/{id}/learning-goal")
    public SkillResponse removeLearningGoal(@PathVariable Long id) {
        return skillService.removeLearningGoal(id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        skillService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
