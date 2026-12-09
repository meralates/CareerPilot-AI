package com.careerpilot.profile;

import com.careerpilot.profile.dto.CvExportRequest;
import com.careerpilot.profile.dto.ProfileResponse;
import com.careerpilot.profile.dto.ProfileUpdateRequest;
import jakarta.validation.Valid;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private final ProfileService profileService;
    private final ProfilePhotoService photoService;
    private final CvExportService cvExportService;

    public ProfileController(ProfileService profileService, ProfilePhotoService photoService,
            CvExportService cvExportService) {
        this.profileService = profileService;
        this.photoService = photoService;
        this.cvExportService = cvExportService;
    }

    @GetMapping
    public ProfileResponse get() {
        return profileService.getProfile();
    }

    @GetMapping("/photo")
    public ResponseEntity<byte[]> photo() {
        ProfilePhotoService.Photo photo = photoService.get();
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(photo.contentType()))
                .header("X-Content-Type-Options", "nosniff")
                .body(photo.content());
    }

    @PostMapping(value = "/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ProfileResponse uploadPhoto(@RequestPart("file") MultipartFile file) {
        photoService.upload(file);
        return profileService.getProfile();
    }

    @DeleteMapping("/photo")
    public ProfileResponse removePhoto() {
        photoService.remove();
        return profileService.getProfile();
    }

    @PostMapping("/export/cv")
    public ResponseEntity<byte[]> exportCv(@Valid @RequestBody(required = false) CvExportRequest request) {
        byte[] docx = cvExportService.export(request == null ? CvExportRequest.all() : request);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(CvExportService.DOCX_CONTENT_TYPE))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"CareerPilot-CV.docx\"")
                .body(docx);
    }

    @PutMapping
    public ProfileResponse update(@Valid @RequestBody ProfileUpdateRequest request) {
        return profileService.updateProfile(request);
    }
}
