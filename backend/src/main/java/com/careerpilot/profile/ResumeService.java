package com.careerpilot.profile;

import com.careerpilot.common.InvalidFileException;
import com.careerpilot.common.ResourceNotFoundException;
import com.careerpilot.profile.dto.ManualResumeRequest;
import com.careerpilot.profile.dto.ResumeResponse;
import com.careerpilot.profile.dto.UpdateExtractedTextRequest;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Master CV ve Application CV'ler birbirinden bağımsız {@link Resume} satırları olarak
 * tutulur (bkz. CLAUDE.md veri modeli kuralları) — bir Application CV yüklemek Master CV'yi
 * asla değiştirmez.
 */
@Service
public class ResumeService {

    private static final String APPLICATION_PDF = "application/pdf";

    private final ResumeRepository resumeRepository;
    private final ResumeStorageService storageService;
    private final ResumeTextExtractor textExtractor;
    private final ProfileService profileService;
    private final long maxFileSizeBytes;

    public ResumeService(
            ResumeRepository resumeRepository,
            ResumeStorageService storageService,
            ResumeTextExtractor textExtractor,
            ProfileService profileService,
            @Value("${app.storage.max-resume-file-size-bytes}") long maxFileSizeBytes) {
        this.resumeRepository = resumeRepository;
        this.storageService = storageService;
        this.textExtractor = textExtractor;
        this.profileService = profileService;
        this.maxFileSizeBytes = maxFileSizeBytes;
    }

    @Transactional
    public List<ResumeResponse> list() {
        Long profileId = profileService.getOrCreateProfile().getId();
        return resumeRepository.findByUserProfileIdOrderByCreatedAtDesc(profileId).stream()
                .map(ResumeResponse::from)
                .toList();
    }

    @Transactional
    public ResumeResponse upload(ResumeType type, MultipartFile file) {
        validateFile(file);
        byte[] bytes = readBytes(file);
        ResumeTextExtractor.ExtractionResult extraction = textExtractor.extract(bytes);

        Resume resume = new Resume();
        resume.setUserProfile(profileService.getOrCreateProfile());
        resume.setType(type);
        resume.setSourceFileName(file.getOriginalFilename());
        resume.setContentType(APPLICATION_PDF);
        resume.setFileSizeBytes(file.getSize());
        resume.setVersion(nextVersion(type));
        resume.setExtractedText(extraction.readable() ? extraction.text() : null);

        String storageKey = storageService.store(toInputStream(bytes));
        resume.setStorageKey(storageKey);

        return ResumeResponse.from(resumeRepository.save(resume));
    }

    /** PDF okunamadığında veya dosya yüklemeden metin girmek için kullanılır. */
    @Transactional
    public ResumeResponse createFromManualText(ManualResumeRequest request) {
        Resume resume = new Resume();
        resume.setUserProfile(profileService.getOrCreateProfile());
        resume.setType(request.type());
        resume.setExtractedText(request.extractedText());
        resume.setVersion(nextVersion(request.type()));
        return ResumeResponse.from(resumeRepository.save(resume));
    }

    @Transactional
    public ResumeResponse updateExtractedText(Long id, UpdateExtractedTextRequest request) {
        Resume resume = findOwned(id);
        resume.setExtractedText(request.extractedText());
        return ResumeResponse.from(resume);
    }

    @Transactional
    public StoredFile downloadFile(Long id) {
        Resume resume = findOwned(id);
        if (resume.getStorageKey() == null) {
            throw new ResourceNotFoundException("This resume has no uploaded file (manual entry only)");
        }
        byte[] content = storageService.read(resume.getStorageKey());
        String fileName = resume.getSourceFileName() != null ? resume.getSourceFileName() : "resume.pdf";
        return new StoredFile(content, fileName, resume.getContentType());
    }

    @Transactional
    public void delete(Long id) {
        Resume resume = findOwned(id);
        storageService.delete(resume.getStorageKey());
        resumeRepository.delete(resume);
    }

    private Resume findOwned(Long id) {
        Long profileId = profileService.getOrCreateProfile().getId();
        return resumeRepository
                .findByIdAndUserProfileId(id, profileId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found: " + id));
    }

    private int nextVersion(ResumeType type) {
        Long profileId = profileService.getOrCreateProfile().getId();
        return resumeRepository.findByUserProfileIdAndTypeOrderByVersionDesc(profileId, type).stream()
                .findFirst()
                .map(resume -> resume.getVersion() + 1)
                .orElse(1);
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidFileException("No file was uploaded");
        }
        if (file.getSize() > maxFileSizeBytes) {
            throw new InvalidFileException("File exceeds the maximum allowed size");
        }
        String contentType = file.getContentType();
        String originalFilename = file.getOriginalFilename();
        boolean looksLikePdf = APPLICATION_PDF.equalsIgnoreCase(contentType)
                || (originalFilename != null && originalFilename.toLowerCase().endsWith(".pdf"));
        if (!looksLikePdf) {
            throw new InvalidFileException("Only PDF files are accepted");
        }
    }

    private byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private InputStream toInputStream(byte[] bytes) {
        return new ByteArrayInputStream(bytes);
    }

    public record StoredFile(byte[] content, String fileName, String contentType) {
    }
}
