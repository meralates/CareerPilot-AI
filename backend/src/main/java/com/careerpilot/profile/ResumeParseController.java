package com.careerpilot.profile;

import com.careerpilot.profile.dto.ApplyParseRequest;
import com.careerpilot.profile.dto.ApplyParseResultResponse;
import com.careerpilot.profile.dto.ResumeParseResultResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/resumes/{resumeId}/parse")
public class ResumeParseController {

    private final CvParsingService cvParsingService;

    public ResumeParseController(CvParsingService cvParsingService) {
        this.cvParsingService = cvParsingService;
    }

    @PostMapping
    public ResumeParseResultResponse parse(
            @PathVariable Long resumeId, @RequestParam(defaultValue = "false") boolean force) {
        return cvParsingService.parse(resumeId, force);
    }

    @GetMapping("/latest")
    public ResumeParseResultResponse getLatest(@PathVariable Long resumeId) {
        return cvParsingService.getLatest(resumeId);
    }

    @PostMapping("/{parseResultId}/apply")
    public ApplyParseResultResponse apply(
            @PathVariable Long resumeId,
            @PathVariable Long parseResultId,
            @Valid @RequestBody ApplyParseRequest request) {
        return cvParsingService.apply(resumeId, parseResultId, request);
    }
}
