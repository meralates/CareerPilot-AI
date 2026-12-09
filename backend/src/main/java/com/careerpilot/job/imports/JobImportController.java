package com.careerpilot.job.imports;

import com.careerpilot.job.imports.JobImportDtos.CommitResponse;
import com.careerpilot.job.imports.JobImportDtos.ImportRequest;
import com.careerpilot.job.imports.JobImportDtos.PreviewResponse;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jobs/import")
public class JobImportController {

    private final JobImportService importService;

    public JobImportController(JobImportService importService) {
        this.importService = importService;
    }

    @GetMapping("/sample")
    public ResponseEntity<String> sample(@RequestParam(defaultValue = "json") String format) {
        boolean csv = "csv".equalsIgnoreCase(format);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(csv ? "sample-jobs.csv" : "sample-jobs.json").build().toString())
                .contentType(csv ? MediaType.parseMediaType("text/csv") : MediaType.APPLICATION_JSON)
                .body(importService.sample(format));
    }

    @PostMapping("/preview")
    public PreviewResponse preview(@Valid @RequestBody ImportRequest request) {
        return importService.preview(request.format(), request.content());
    }

    @PostMapping("/commit")
    public CommitResponse commit(@Valid @RequestBody ImportRequest request) {
        return importService.commit(request.format(), request.content(), Boolean.TRUE.equals(request.includeDuplicates()));
    }
}
