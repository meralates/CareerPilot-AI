package com.careerpilot.profile;

import com.careerpilot.profile.dto.WorkExperienceRequest;
import com.careerpilot.profile.dto.WorkExperienceResponse;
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
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/work-experience")
public class WorkExperienceController {

    private final WorkExperienceService workExperienceService;

    public WorkExperienceController(WorkExperienceService workExperienceService) {
        this.workExperienceService = workExperienceService;
    }

    @GetMapping
    public List<WorkExperienceResponse> list() {
        return workExperienceService.list();
    }

    @PostMapping
    public ResponseEntity<WorkExperienceResponse> create(@Valid @RequestBody WorkExperienceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(workExperienceService.create(request));
    }

    @PutMapping("/{id}")
    public WorkExperienceResponse update(@PathVariable Long id, @Valid @RequestBody WorkExperienceRequest request) {
        return workExperienceService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        workExperienceService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
