package com.careerpilot.analysis;

import com.careerpilot.analysis.dto.SmartImportDtos.ExtractPreview;
import com.careerpilot.analysis.dto.SmartImportDtos.ExtractRequest;
import com.careerpilot.analysis.dto.SmartImportDtos.SaveRequest;
import com.careerpilot.analysis.dto.SmartImportDtos.SaveResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jobs/import/smart")
public class SmartJobImportController {

    private final SmartJobImportService service;

    public SmartJobImportController(SmartJobImportService service) {
        this.service = service;
    }

    @PostMapping("/extract")
    public ExtractPreview extract(@Valid @RequestBody ExtractRequest request) {
        return service.extract(request.text(), request.url());
    }

    @PostMapping("/save")
    public ResponseEntity<SaveResponse> save(@Valid @RequestBody SaveRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.save(request.job(), request.analyze()));
    }
}
