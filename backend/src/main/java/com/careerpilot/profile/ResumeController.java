package com.careerpilot.profile;

import com.careerpilot.profile.dto.ManualResumeRequest;
import com.careerpilot.profile.dto.ResumeResponse;
import com.careerpilot.profile.dto.UpdateExtractedTextRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * CV dosyalarına erişim yalnızca bu uç noktalar üzerinden, kimliği doğrulanmış istekle
 * mümkündür (global güvenlik yapılandırması zaten {@code hasRole("USER")} gerektiriyor) —
 * dosyalar hiçbir zaman statik/public bir yoldan servis edilmez.
 */
@RestController
@RequestMapping("/api/resumes")
public class ResumeController {

    private final ResumeService resumeService;

    public ResumeController(ResumeService resumeService) {
        this.resumeService = resumeService;
    }

    @GetMapping
    public List<ResumeResponse> list() {
        return resumeService.list();
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ResumeResponse> upload(
            @RequestParam ResumeType type, @RequestPart("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED).body(resumeService.upload(type, file));
    }

    @PostMapping("/manual")
    public ResponseEntity<ResumeResponse> createFromManualText(@Valid @RequestBody ManualResumeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(resumeService.createFromManualText(request));
    }

    @PutMapping("/{id}/extracted-text")
    public ResumeResponse updateExtractedText(
            @PathVariable Long id, @Valid @RequestBody UpdateExtractedTextRequest request) {
        return resumeService.updateExtractedText(id, request);
    }

    @GetMapping("/{id}/file")
    public ResponseEntity<byte[]> downloadFile(@PathVariable Long id) {
        ResumeService.StoredFile file = resumeService.downloadFile(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + file.fileName() + "\"")
                .body(file.content());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        resumeService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
